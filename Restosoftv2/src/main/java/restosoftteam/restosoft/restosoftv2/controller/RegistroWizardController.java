package restosoftteam.restosoft.restosoftv2.controller;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import restosoftteam.restosoft.restosoftv2.dto.request.RegistroWizardRequest;
import restosoftteam.restosoft.restosoftv2.security.ratelimit.RateLimiterService;
import restosoftteam.restosoft.restosoftv2.service.RegistroWizardService;

import java.time.Duration;

@RestController
@RequestMapping("/api/registro")
@RequiredArgsConstructor
public class RegistroWizardController {

    private final RegistroWizardService registroWizardService;
    private final RateLimiterService rateLimiterService;

    /**
     * Endpoint PÚBLICO de alta de empresas: sin límite cualquier persona podía
     * crear empresas y administradores en masa. Se permite un número bajo de
     * registros por IP y minuto; los errores ya no se atrapan aquí: caen al
     * GlobalExceptionHandler (email duplicado → 409, datos inválidos → 400)
     * y no se filtra el mensaje interno de la excepción.
     */
    @PostMapping(value = "/wizard-completo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> registrarTodo(
            @RequestPart("datos") RegistroWizardRequest request,
            @RequestParam(value = "imagenAdmin", required = false) MultipartFile imagenAdmin,
            HttpServletRequest httpRequest) {

        rateLimiterService.validar(
                "registro:" + RateLimiterService.ipCliente(httpRequest),
                5,
                Duration.ofMinutes(1));

        registroWizardService.registrarTodo(request, imagenAdmin);

        return ResponseEntity.ok("Empresa, Administrador y Plano guardados con éxito");
    }
}
