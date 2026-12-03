package restosoftteam.restosoft.restosoftv2.service.serviceimpl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;
import restosoftteam.restosoft.restosoftv2.dto.request.VentaRequest;
import restosoftteam.restosoft.restosoftv2.dto.response.ConfiguracionPagoPublicaResponse;
import restosoftteam.restosoft.restosoftv2.dto.response.EpaycoResponseDto;
import restosoftteam.restosoft.restosoftv2.enums.EstadoMesa;
import restosoftteam.restosoft.restosoftv2.exception.RecursoNoEncontradoException;
import restosoftteam.restosoft.restosoftv2.exception.ValorInconsistenteException;
import restosoftteam.restosoft.restosoftv2.model.*;
import restosoftteam.restosoft.restosoftv2.repository.*;
import restosoftteam.restosoft.restosoftv2.service.PagoService;
import restosoftteam.restosoft.restosoftv2.service.VentaService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

@Slf4j
@Service
public class PagoServiceImpl implements PagoService {

    private final ConfiguracionPasarelaRepository pasarelaRepository;
    private final MetodoPagoRepository metodoPagoRepository;
    private final VentaService ventaService;
    private final PedidoRepository pedidoRepository;
    private final DetallePedidoRepository detallePedidoRepository;
    private final MesaRepository mesaRepository;
    private final PedidoMesaRepository pedidoMesaRepository;
    private final ReferenciaPagoProcesadaRepository referenciaPagoProcesadaRepository;

    /**
     * RestTemplate con timeouts: sin ellos, si ePayco se cuelga el hilo
     * de la petición (y la transacción) quedaba bloqueado indefinidamente.
     */
    private final RestTemplate restTemplate = construirRestTemplate();

    private static RestTemplate construirRestTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5_000);
        factory.setReadTimeout(10_000);
        return new RestTemplate(factory);
    }

    public PagoServiceImpl(ConfiguracionPasarelaRepository pasarelaRepository,
                           MetodoPagoRepository metodoPagoRepository,
                           VentaService ventaService,
                           PedidoRepository pedidoRepository,
                           DetallePedidoRepository detallePedidoRepository,
                           MesaRepository mesaRepository,
                           PedidoMesaRepository pedidoMesaRepository,
                           ReferenciaPagoProcesadaRepository referenciaPagoProcesadaRepository) {
        this.pasarelaRepository = pasarelaRepository;
        this.metodoPagoRepository = metodoPagoRepository;
        this.ventaService = ventaService;
        this.pedidoRepository = pedidoRepository;
        this.detallePedidoRepository = detallePedidoRepository;
        this.mesaRepository = mesaRepository;
        this.pedidoMesaRepository = pedidoMesaRepository;
        this.referenciaPagoProcesadaRepository = referenciaPagoProcesadaRepository;
    }

    @Override
    public ConfiguracionPagoPublicaResponse obtenerConfiguracionPublica(Integer idEmpresa) {
        return pasarelaRepository.findByEmpresa_IdAndPasarelaAndActivoTrue(idEmpresa, "EPAYCO")
                .map(config -> ConfiguracionPagoPublicaResponse.builder()
                        .publicKey(config.getPublicKey())
                        .environment("sandbox")
                        .proveedor(config.getPasarela())
                        .activo(config.getActivo())
                        .build())
                // Sin configuración activa: se responde inactivo. Antes se devolvía
                // una publicKey hardcodeada (residuo) que enmascaraba la falta de configuración.
                .orElseGet(() -> ConfiguracionPagoPublicaResponse.builder()
                        .publicKey(null)
                        .environment("sandbox")
                        .proveedor("EPAYCO")
                        .activo(false)
                        .build());
    }

    @Override
    @Transactional
    public void procesarPagoConfirmado(String refPayco, String estado, Double monto, Integer idPedido, Integer idEmpresa, Integer idUsuario) {

        if (refPayco == null || refPayco.isBlank()) {
            throw new ValorInconsistenteException("La referencia de pago (x_ref_payco) es obligatoria.");
        }

        // 1. IDEMPOTENCIA: una misma referencia solo se procesa una vez.
        //    Si ya está confirmada, se responde OK para que ePayco deje de reintentar.
        if (referenciaPagoProcesadaRepository.existsByRefPaycoIgnoreCase(refPayco)) {
            log.info("Referencia ePayco {} ya procesada: se ignora la confirmación repetida.", refPayco);
            return;
        }

        // 2. Verificar la referencia DIRECTAMENTE con ePayco (fuente de verdad).
        String url = "https://secure.epayco.co/validation/v1/reference/" + refPayco;
        EpaycoResponseDto epaycoResponse;
        try {
            epaycoResponse = restTemplate.getForObject(url, EpaycoResponseDto.class);
        } catch (Exception e) {
            log.error("Fallo consultando referencia ePayco {}: {}", refPayco, e.getMessage());
            throw new ValorInconsistenteException("La transacción no pudo ser verificada con ePayco.");
        }

        if (epaycoResponse == null || !Boolean.TRUE.equals(epaycoResponse.getSuccess())) {
            throw new ValorInconsistenteException("La transacción no pudo ser verificada con ePayco.");
        }

        EpaycoResponseDto.EpaycoDataDto transData = epaycoResponse.getData();
        if (transData == null) throw new ValorInconsistenteException("Datos de transacción ePayco vacíos.");

        String state = transData.getXTransactionState();
        if (!"Aceptada".equalsIgnoreCase(state)) {
            throw new ValorInconsistenteException("La transacción ePayco no fue aprobada.");
        }

        // 3. El monto anunciado debe coincidir con el monto REAL de la transacción
        //    (antes se confiaba ciegamente en el monto recibido: se podía confirmar
        //     un pago de $1 para un pedido de $500.000).
        if (monto == null || transData.getXAmount() == null) {
            throw new ValorInconsistenteException("El monto de la transacción es obligatorio.");
        }

        BigDecimal montoReal = BigDecimal.valueOf(transData.getXAmount());
        BigDecimal montoAnunciado = BigDecimal.valueOf(monto);
        if (montoReal.subtract(montoAnunciado).abs().compareTo(new BigDecimal("0.01")) > 0) {
            log.warn("Monto inconsistente ref {}: anunciado {}, real ePayco {}", refPayco, monto, montoReal);
            throw new ValorInconsistenteException("El monto reportado no coincide con la transacción ePayco.");
        }

        // 4. La transacción debe corresponder al pedido anunciado (x_id_invoice).
        if (transData.getXIdInvoice() == null || !transData.getXIdInvoice().equals(idPedido)) {
            throw new ValorInconsistenteException("La transacción ePayco no corresponde al pedido indicado.");
        }

        // 5. La empresa anunciada debe coincidir con la de la transacción (x_extra1).
        if (idEmpresa == null || (transData.getXExtra1() != null && !transData.getXExtra1().equals(idEmpresa))) {
            throw new ValorInconsistenteException("La transacción ePayco no corresponde a la empresa indicada.");
        }

        // 6. El pedido debe existir y NO estar ya pagado (no crear ventas duplicadas).
        Pedido pedido = pedidoRepository.findById(idPedido)
                .orElseThrow(() -> new RecursoNoEncontradoException("Pedido no encontrado tras confirmación ePayco"));

        if ("PAGADO".equalsIgnoreCase(pedido.getEstado())) {
            log.info("Pedido {} ya estaba pagado: se ignora la confirmación repetida.", idPedido);
            return;
        }

        pedido.setEstado("PAGADO");
        pedido.setTipoPago("ONLINE");
        pedidoRepository.save(pedido);

        List<DetallePedido> detalles = detallePedidoRepository.findAllByPedido_Id(pedido.getId());
        for (DetallePedido det : detalles) {
            for (UnidadPreparacion uni : det.getUnidades()) {
                uni.setEstado("PAGADO");
            }
        }
        detallePedidoRepository.saveAll(detalles);

        List<PedidoMesa> mesasDelPedido = pedidoMesaRepository.findByPedido_Id(pedido.getId());
        for (PedidoMesa pm : mesasDelPedido) {
            Mesa mesa = pm.getMesa();
            mesa.setEstado(EstadoMesa.LIBRE);
            mesaRepository.save(mesa);
        }

        Integer idMetodoPago = metodoPagoRepository.findAll().stream()
                .filter(m -> m.getNombre().equalsIgnoreCase("TARJETA") || m.getNombre().equalsIgnoreCase("EPAYCO"))
                .findFirst()
                .map(MetodoPago::getId)
                .orElse(1);

        VentaRequest ventaRequest = new VentaRequest();
        ventaRequest.setIdPedido(idPedido);
        ventaRequest.setIdEmpresa(idEmpresa);
        ventaRequest.setIdUsuario(idUsuario);
        ventaRequest.setValorTotal(montoReal.doubleValue());
        ventaRequest.setObservaciones("Pago electrónico aprobado ePayco Ref: " + refPayco);
        ventaRequest.setIdMetodosPago(Collections.singleton(idMetodoPago));

        ventaService.registrarVenta(ventaRequest);

        // 7. Persistir la referencia como usada (idempotencia definitiva).
        referenciaPagoProcesadaRepository.save(ReferenciaPagoProcesada.builder()
                .refPayco(refPayco)
                .idPedido(idPedido)
                .monto(montoReal.doubleValue())
                .fechaConfirmacion(LocalDateTime.now())
                .build());
    }
}
