package restosoftteam.restosoft.restosoftv2.service.serviceimpl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import restosoftteam.restosoft.restosoftv2.dto.request.VentaRequest;
import restosoftteam.restosoft.restosoftv2.dto.response.VentaResponse;
import restosoftteam.restosoft.restosoftv2.exception.RecursoNoEncontradoException;
import restosoftteam.restosoft.restosoftv2.exception.ValorInconsistenteException;
import restosoftteam.restosoft.restosoftv2.mapper.VentaMapper;
import restosoftteam.restosoft.restosoftv2.model.*;
import restosoftteam.restosoft.restosoftv2.repository.*;
import restosoftteam.restosoft.restosoftv2.service.VentaService;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VentaServiceImpl implements VentaService {
    private final VentaRepository ventaRepository;
    private final PedidoRepository pedidoRepository;
    private final DetallePedidoRepository detallePedidoRepository;
    private final UsuarioRepository usuarioRepository;
    private final EmpresaRepository empresaRepository;
    private final EmpresaUsuarioRepository empresaUsuarioRepository;
    private final MetodoPagoRepository metodoPagoRepository;
    private final VentaMapper ventaMapper;

    @Override
    @Transactional
    public VentaResponse registrarVenta(VentaRequest request) {
        if (request.getValorTotal() == null || request.getValorTotal() <= 0) {
            throw new ValorInconsistenteException("El valor total de la venta debe ser mayor que cero.");
        }

        Pedido pedido = pedidoRepository.findById(request.getIdPedido())
                .orElseThrow(() -> new RecursoNoEncontradoException("Pedido no encontrado"));
        Usuario usuario = usuarioRepository.findById(request.getIdUsuario())
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));
        Empresa empresa = empresaRepository.findById(request.getIdEmpresa())
                .orElseThrow(() -> new RecursoNoEncontradoException("Empresa no encontrada"));

        // El pedido debe pertenecer a la empresa que registra la venta
        if (!pedido.getEmpresa().getId().equals(empresa.getId())) {
            throw new ValorInconsistenteException("El pedido no pertenece a la empresa indicada.");
        }

        // El usuario responsable debe pertenecer a la empresa (relación empresa_usuario)
        if (!empresaUsuarioRepository.existsByUsuarioIdAndEmpresaId(usuario.getId(), empresa.getId())) {
            throw new ValorInconsistenteException("El usuario no pertenece a la empresa indicada.");
        }

        // Anti-fraude: el total anunciado no puede superar de forma anómala
        // el subtotal real de los detalles del pedido (el precio del detalle
        // ya se recalcula desde el catálogo al crear el pedido).
        java.math.BigDecimal subtotalDetalles = java.math.BigDecimal.ZERO;
        for (DetallePedido det : detallePedidoRepository.findAllByPedido_Id(pedido.getId())) {
            int cantidad = det.getUnidades() != null ? det.getUnidades().size() : det.getCantidad();
            subtotalDetalles = subtotalDetalles.add(det.getPrecioUnitario().multiply(java.math.BigDecimal.valueOf(cantidad)));
        }
        if (subtotalDetalles.compareTo(java.math.BigDecimal.ZERO) > 0
                && java.math.BigDecimal.valueOf(request.getValorTotal())
                        .compareTo(subtotalDetalles.multiply(new java.math.BigDecimal("1.5"))) > 0) {
            throw new ValorInconsistenteException("El total de la venta supera de forma anómala el subtotal del pedido.");
        }

        Venta venta;
        java.util.Optional<Venta> existingVenta = ventaRepository.findByIdpedido_Id(request.getIdPedido());

        if (existingVenta.isPresent()) {
            venta = existingVenta.get();
            venta.setValorTotal(java.math.BigDecimal.valueOf(request.getValorTotal()));
            venta.setObservaciones(request.getObservaciones());
            venta.setIdusuario(usuario);
            venta.setFecha(request.getFecha() != null ? request.getFecha().atZone(java.time.ZoneId.systemDefault()).toInstant() : Instant.now());

            // El pago ya ocurrió: tanto la venta como el pedido quedan PAGADO
            venta.setEstadoPago("PAGADO");
            pedido.setEstado("PAGADO");
            pedidoRepository.save(pedido);
        } else {
            venta = ventaMapper.toEntity(request);
            venta.setIdpedido(pedido);
            venta.setIdusuario(usuario);
            venta.setIdempresa(empresa);
            venta.setFecha(request.getFecha() != null ? request.getFecha().atZone(java.time.ZoneId.systemDefault()).toInstant() : Instant.now());

            // Coherencia de estados: una venta registrada tras el pago es PAGADO
            // (antes quedaba PENDIENTE y devolvía el pedido a PENDIENTE).
            venta.setEstadoPago("PAGADO");
            pedido.setEstado("PAGADO");
            pedidoRepository.save(pedido);
        }

        // Asignar métodos de pago
        if (request.getIdMetodosPago() != null && !request.getIdMetodosPago().isEmpty()) {
            Set<MetodoPago> metodos = request.getIdMetodosPago().stream()
                    .map(id -> metodoPagoRepository.findById(id)
                            .orElseThrow(() -> new RecursoNoEncontradoException("Método de pago no encontrado")))
                    .collect(Collectors.toSet());
            venta.setMetodosPago(metodos);
        }

        venta = ventaRepository.save(venta);
        return ventaMapper.toResponse(venta);
    }

    @Override
    public List<VentaResponse> listarPorEmpresa(Integer idEmpresa) {
        return ventaRepository.findByIdempresa_Id(idEmpresa)
                .stream()
                .map(ventaMapper::toResponse) // ← usamos el mapper
                .collect(Collectors.toList());
    }

    @Override
    public List<VentaResponse> listarPorFecha(LocalDate fecha, Integer idEmpresa) {
        Instant inicio = fecha.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant();
        Instant fin = fecha.atTime(LocalTime.MAX).atZone(java.time.ZoneId.systemDefault()).toInstant();
        return ventaRepository.findByFechaBetween(inicio, fin).stream()
                .filter(v -> v.getIdempresa().getId().equals(idEmpresa))
                .map(ventaMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public Double obtenerTotalDia(LocalDate fecha, Integer idEmpresa) {
        Instant inicio = fecha.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant();
        Instant fin = fecha.atTime(LocalTime.MAX).atZone(java.time.ZoneId.systemDefault()).toInstant();
        Double total = ventaRepository.sumTotalByDateRange(inicio, fin, idEmpresa);
        return total != null ? total : 0.0;
    }
}