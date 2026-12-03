package restosoftteam.restosoft.restosoftv2.service;

import restosoftteam.restosoft.restosoftv2.dto.request.DetallePedidoRequest;
import restosoftteam.restosoft.restosoftv2.dto.response.DetallePedidoResponse;

import java.util.List;

public interface DetallePedidoService {
    List<DetallePedidoResponse> listAllByPedidoId(int idPedido);
    DetallePedidoResponse findByDetallePedidoId(Integer id, Integer idEmpresa);
    DetallePedidoResponse save(DetallePedidoRequest request, Integer idEmpresa);
    DetallePedidoResponse update(DetallePedidoRequest detallePedidoRequest, Integer id, Integer idEmpresa);
    void deleteByid(Integer id, Integer idEmpresa);
    void actualizarEstadoUnidad(Integer idUnidad, String estado);
}
