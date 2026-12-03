package restosoftteam.restosoft.restosoftv2.service.serviceimpl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import restosoftteam.restosoft.restosoftv2.dto.request.PromocionRequest;
import restosoftteam.restosoft.restosoftv2.dto.response.PromocionResponse;
import restosoftteam.restosoft.restosoftv2.exception.RecursoNoEncontradoException;
import restosoftteam.restosoft.restosoftv2.mapper.PromocionMapper;
import restosoftteam.restosoft.restosoftv2.model.Empresa;
import restosoftteam.restosoft.restosoftv2.model.Plato;
import restosoftteam.restosoft.restosoftv2.model.Promocion;
import restosoftteam.restosoft.restosoftv2.repository.EmpresaRepository;
import restosoftteam.restosoft.restosoftv2.repository.PlatoRepository;
import restosoftteam.restosoft.restosoftv2.repository.PromocionRepository;
import restosoftteam.restosoft.restosoftv2.service.PromocionService;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class PromocionServiceImpl implements PromocionService {
    private final PromocionRepository promocionRepository;
    private final EmpresaRepository empresaRepository;
    private final PlatoRepository platoRepository;
    private final PromocionMapper mapper;

    @Override
    @Transactional
    public PromocionResponse save(PromocionRequest request) {
        Empresa empresa = empresaRepository.findById(request.getIdEmpresa())
                .orElseThrow(() -> new RecursoNoEncontradoException("Empresa no encontrada"));
        Promocion promocion = mapper.toEntity(request);
        promocion.setIdempresa(empresa);
        promocion.setEstado(request.getEstado() != null ? request.getEstado() : "ACTIVA");

        // Asignar platos desde el request, verificando que pertenecen a la empresa
        // (antes se podían cruzar platos de otras empresas en la promoción)
        asignarPlatosValidados(promocion, request);

        promocion = promocionRepository.save(promocion);
        return buildResponse(promocion);
    }

    @Override
    @Transactional
    public PromocionResponse update(Integer id, PromocionRequest request) {
        Promocion promocion = promocionRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Promoción no encontrada"));

        // La promoción debe pertenecer a la empresa del token (evita IDOR)
        if (request.getIdEmpresa() != null && !promocion.getIdempresa().getId().equals(request.getIdEmpresa())) {
            throw new RecursoNoEncontradoException("Promoción no encontrada");
        }

        mapper.updateEntityFromDto(request, promocion);
        if (request.getEstado() != null) {
            promocion.setEstado(request.getEstado());
        }

        // Actualizar platos validando pertenencia a la empresa
        asignarPlatosValidados(promocion, request);

        promocion = promocionRepository.save(promocion);
        return buildResponse(promocion);
    }

    @Override
    @Transactional
    public void delete(Integer id, Integer idEmpresa) {
        Promocion promocion = promocionRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Promoción no encontrada"));

        // La promoción debe pertenecer a la empresa del token (evita IDOR)
        if (idEmpresa != null && !promocion.getIdempresa().getId().equals(idEmpresa)) {
            throw new RecursoNoEncontradoException("Promoción no encontrada");
        }
        promocionRepository.delete(promocion);
    }

    @Override
    public PromocionResponse findById(Integer id, Integer idEmpresa) {
        Promocion promocion = promocionRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Promoción no encontrada"));

        if (idEmpresa != null && !promocion.getIdempresa().getId().equals(idEmpresa)) {
            throw new RecursoNoEncontradoException("Promoción no encontrada");
        }
        return buildResponse(promocion);
    }

    /**
     * Asigna los platos de la promoción verificando que cada plato
     * pertenezca a la empresa de la promoción.
     */
    private void asignarPlatosValidados(Promocion promocion, PromocionRequest request) {
        if (request.getIdsPlatos() != null && !request.getIdsPlatos().isEmpty()) {
            List<Plato> platos = platoRepository.findAllById(request.getIdsPlatos());
            boolean ajeno = platos.stream()
                    .anyMatch(p -> p.getEmpresa() == null
                            || !p.getEmpresa().getId().equals(request.getIdEmpresa()));
            if (ajeno) {
                throw new RecursoNoEncontradoException("Uno de los platos indicados no pertenece a la empresa.");
            }
            promocion.setPlatos(platos);
        } else {
            promocion.setPlatos(new ArrayList<>());
        }
    }

    @Override
    public List<PromocionResponse> findAllByEmpresa(Integer idEmpresa) {
        return promocionRepository.findByIdempresa_Id(idEmpresa)
                .stream()
                .map(this::buildResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<PromocionResponse> findVigentes(Integer idEmpresa) {
        return promocionRepository.findPromocionesVigentes()
                .stream()
                .filter(p -> idEmpresa == null
                        || (p.getIdempresa() != null && p.getIdempresa().getId().equals(idEmpresa)))
                .map(this::buildResponse)
                .collect(Collectors.toList());
    }

    private PromocionResponse buildResponse(Promocion p) {
        List<Integer> idsPlatos = p.getPlatos() != null
                ? p.getPlatos().stream().map(Plato::getId).collect(Collectors.toList())
                : new ArrayList<>();
        return PromocionResponse.builder()
                .id(p.getId())
                .nombre(p.getNombre())
                .descripcion(p.getDescripcion())
                .valorDescuento(p.getValorDescuento())
                .fechaInicio(p.getFechaInicio())
                .fechaFin(p.getFechaFin())
                .estado(p.getEstado())
                .idsPlatos(idsPlatos)
                .build();
    }
}