package restosoftteam.restosoft.restosoftv2.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.*;
import restosoftteam.restosoft.restosoftv2.dto.request.AsistenciaRequest;
import restosoftteam.restosoft.restosoftv2.dto.request.MarcarAsistenciaRequest;
import restosoftteam.restosoft.restosoftv2.dto.response.AsistenciaResponse;
import restosoftteam.restosoft.restosoftv2.dto.response.MarcarAsistenciaResponse;
import restosoftteam.restosoft.restosoftv2.security.annotation.IdEmpresa;
import restosoftteam.restosoft.restosoftv2.security.ratelimit.RateLimiterService;
import restosoftteam.restosoft.restosoftv2.service.AsistenciaService;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.List;

@RestController
@RequestMapping("/api/asistencias")
@RequiredArgsConstructor
public class AsistenciaController {

    private final AsistenciaService asistenciaService;
    private final RateLimiterService rateLimiterService;

    /**
     * Clave compartida del kiosco (OPCIONAL): si se define la propiedad
     * restosoft.kiosco.api-key (p. ej. por variable de entorno KIOSCO_API_KEY),
     * el kiosco debe enviar el header X-Kiosco-Key en cada marcaje. Sin la
     * propiedad el endpoint sigue funcionando como antes (clave vacía).
     * Con ella se evita que cualquier persona fuera del local marque asistencia
     * desde internet con un código de barras conocido.
     */
    @Value("${restosoft.kiosco.api-key:}")
    private String kioscoApiKey;

    @PostMapping("/entrada")
    public ResponseEntity<AsistenciaResponse> registrarEntrada(@Valid @RequestBody AsistenciaRequest request) {
        return new ResponseEntity<>(asistenciaService.registrarEntrada(request), HttpStatus.CREATED);
    }

    @PatchMapping("/{id}/salida")
    public ResponseEntity<AsistenciaResponse> registrarSalida(@PathVariable Integer id) {
        return ResponseEntity.ok(asistenciaService.registrarSalida(id));
    }

    @GetMapping("/usuario/{idUsuario}")
    public ResponseEntity<List<AsistenciaResponse>> listarAsistencias(
            @PathVariable Integer idUsuario, @IdEmpresa Integer idEmpresa) {
        return ResponseEntity.ok(asistenciaService.listarAsistenciasPorUsuario(idUsuario, idEmpresa));
    }

    @PostMapping("/marcar")
    public ResponseEntity<MarcarAsistenciaResponse> marcarPorCodigo(
            @Valid @RequestBody MarcarAsistenciaRequest request,
            HttpServletRequest httpRequest) {

        // 1. Verificación opcional de la clave del kiosco (comparación en tiempo
        //    constante para no filtrar la clave por tiempos de respuesta).
        if (kioscoApiKey != null && !kioscoApiKey.isBlank()) {

            String recibida = httpRequest.getHeader("X-Kiosco-Key");

            if (recibida == null
                    || !MessageDigest.isEqual(
                            recibida.getBytes(StandardCharsets.UTF_8),
                            kioscoApiKey.getBytes(StandardCharsets.UTF_8))) {

                throw new AccessDeniedException("Kiosco no autorizado.");
            }
        }

        // 2. Límite por IP: el kiosco escanea rápido (60/min es generoso para
        //    un turno completo) pero frena marcas automatizadas desde internet.
        rateLimiterService.validar(
                "kiosco:" + RateLimiterService.ipCliente(httpRequest),
                60,
                Duration.ofMinutes(1));

        return ResponseEntity.ok(asistenciaService.marcarPorCodigoBarras(request));
    }
}
