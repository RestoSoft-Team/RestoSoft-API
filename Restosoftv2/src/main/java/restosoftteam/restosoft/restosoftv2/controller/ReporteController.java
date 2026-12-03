package restosoftteam.restosoft.restosoftv2.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import restosoftteam.restosoft.restosoftv2.dto.response.ReporteAsistenciaResponse;
import restosoftteam.restosoft.restosoftv2.security.annotation.IdEmpresa;
import restosoftteam.restosoft.restosoftv2.service.ReporteService;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/reportes")
@RequiredArgsConstructor
public class ReporteController {

    private final ReporteService reporteService;

    // GET /api/reportes/asistencia?inicio=2025-01-01&fin=2025-01-31
    // El idEmpresa se resuelve EXCLUSIVAMENTE del JWT (no se acepta por query:
    // antes cualquier usuario podía consultar reportes de otra empresa).
    @GetMapping("/asistencia")
    public ResponseEntity<List<ReporteAsistenciaResponse>> reporteAsistencia(
            @IdEmpresa Integer idEmpresa,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin) {
        return ResponseEntity.ok(reporteService.reporteAsistenciaEmpleados(idEmpresa, inicio, fin));
    }
}
