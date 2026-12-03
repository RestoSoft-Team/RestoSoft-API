package restosoftteam.restosoft.restosoftv2.security.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import restosoftteam.restosoft.restosoftv2.security.exception.JwtAuthenticationException;
import restosoftteam.restosoft.restosoftv2.security.exception.TokenExpiradoException;
import restosoftteam.restosoft.restosoftv2.security.exception.TokenInvalidoException;
import restosoftteam.restosoft.restosoftv2.security.jwt.JwtService;
import restosoftteam.restosoft.restosoftv2.security.model.UsuarioAutenticado;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final ObjectMapper objectMapper;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        String authorizationHeader = request.getHeader("Authorization");

        if (authorizationHeader == null ||
                !authorizationHeader.startsWith("Bearer ")) {

            filterChain.doFilter(request, response);
            return;

        }

        String token = authorizationHeader.substring(7);

        Claims claims;

        try {

            jwtService.validarToken(token);
            claims = jwtService.obtenerClaims(token);

        } catch (TokenExpiradoException |
                 TokenInvalidoException |
                 JwtAuthenticationException e) {

            escribirRespuestaNoAutorizada(response, e.getMessage());
            return;

        } catch (Exception e) {

            escribirRespuestaNoAutorizada(response, "El token no es válido.");
            return;

        }

        Integer usuarioId = claims.get("usuarioId", Integer.class);

        Integer empresaId = claims.get("empresaId", Integer.class);

        String rol = claims.get("rol", String.class);

        String email = claims.getSubject();

        UsuarioAutenticado usuarioAutenticado =
                new UsuarioAutenticado(

                        usuarioId,

                        empresaId,

                        email,

                        rol

                );

        List<SimpleGrantedAuthority> authorities = rol == null || rol.isBlank()
                ? List.of()
                : List.of(new SimpleGrantedAuthority("ROLE_" + rol));

        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(

                        usuarioAutenticado,

                        null,

                        authorities

                );

        SecurityContextHolder
                .getContext()
                .setAuthentication(authentication);

        filterChain.doFilter(request, response);

    }

    /**
     * Responde 401 en formato JSON uniforme cuando el token es inválido o expiró.
     * Las excepciones lanzadas desde un filtro no llegan al @RestControllerAdvice,
     * por eso la respuesta se escribe aquí directamente.
     */
    private void escribirRespuestaNoAutorizada(HttpServletResponse response,
                                               String mensaje) throws IOException {

        SecurityContextHolder.clearContext();

        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");

        Map<String, Object> body = new HashMap<>();

        body.put("timestamp", LocalDateTime.now().toString());
        body.put("status", HttpStatus.UNAUTHORIZED.value());
        body.put("error", "No autorizado");
        body.put("message", mensaje);

        objectMapper.writeValue(response.getWriter(), body);

    }

}
