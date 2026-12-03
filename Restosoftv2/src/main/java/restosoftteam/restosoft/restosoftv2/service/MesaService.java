package restosoftteam.restosoft.restosoftv2.service;


import restosoftteam.restosoft.restosoftv2.dto.request.MesaRequest;
import restosoftteam.restosoft.restosoftv2.dto.response.MesaResponse;

import java.util.List;

public interface MesaService {
    MesaResponse crearMesa (MesaRequest mesaRequest);

    MesaResponse crearMesaConZonaReal(MesaRequest mesaRequest, Integer idZonaReal);

    MesaResponse actualizarMesa (MesaRequest mesaRequest, Integer idMesa, Integer idEmpresa);

    void intercambiarNumeroMesa (Integer idMesaA, Integer idMesaB, Integer idEmpresa);

    void intercambiarUbicacionMesa(Integer idMesaA, Integer idMesaB, Integer idEmpresa);

    List<MesaResponse> obtenerMesasPorEmpresa(Integer idEmpresa);
}
