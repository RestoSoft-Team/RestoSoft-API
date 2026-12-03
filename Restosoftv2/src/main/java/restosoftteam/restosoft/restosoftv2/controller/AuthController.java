package restosoftteam.restosoft.restosoftv2.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import restosoftteam.restosoft.restosoftv2.dto.request.LoginRequest;
import restosoftteam.restosoft.restosoftv2.dto.response.LoginResponse;
import restosoftteam.restosoft.restosoftv2.security.ratelimit.RateLimiterService;
import restosoftteam.restosoft.restosoftv2.service.AuthService;

import java.time.Duration;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final RateLimiterService rateLimiterService;

    /** Intentos de login por IP y minuto: frena fuerza bruta sin bloquear al usuario real. */
    private static final int INTENTOS_LOGIN_POR_MINUTO = 10;

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest) {

        rateLimiterService.validar(
                "login:" + RateLimiterService.ipCliente(httpRequest),
                INTENTOS_LOGIN_POR_MINUTO,
                Duration.ofMinutes(1));

        return ResponseEntity.ok(
                authService.login(request)
        );
    }

    @PostMapping("/configuracion")
    public ResponseEntity<LoginResponse> loginConfiguracion(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest) {

        rateLimiterService.validar(
                "login-config:" + RateLimiterService.ipCliente(httpRequest),
                INTENTOS_LOGIN_POR_MINUTO,
                Duration.ofMinutes(1));

        return ResponseEntity.ok(
                authService.loginConfiguracion(request)
        );
    }

    @PostMapping("/cliente")
    public ResponseEntity<LoginResponse> loginCliente(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest) {

        rateLimiterService.validar(
                "login-cliente:" + RateLimiterService.ipCliente(httpRequest),
                INTENTOS_LOGIN_POR_MINUTO,
                Duration.ofMinutes(1));

        return ResponseEntity.ok(
                authService.loginCliente(request)
        );
    }

}
