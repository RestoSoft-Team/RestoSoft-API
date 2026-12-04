package restosoftteam.restosoft.restosoftv2.security.resolver;

import org.springframework.core.MethodParameter;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import restosoftteam.restosoft.restosoftv2.security.annotation.IdUsuario;
import restosoftteam.restosoft.restosoftv2.security.exception.JwtAuthenticationException;
import restosoftteam.restosoft.restosoftv2.security.model.UsuarioAutenticado;
import org.springframework.web.context.request.NativeWebRequest;


/**
 * Resuelve el idUsuario EXCLUSIVAMENTE desde el JWT.
 * No se acepta el header "idusuario" enviado por el cliente: permitía
 * operar con la identidad de otro usuario (IDOR).
 */
@Component
public class IdUsuarioArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(IdUsuario.class)
                && Integer.class.equals(parameter.getParameterType());
    }

    @Override
    public Object resolveArgument(
            MethodParameter parameter,
            ModelAndViewContainer mavContainer,
            NativeWebRequest webRequest,
            WebDataBinderFactory binderFactory) {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !(authentication.getPrincipal() instanceof UsuarioAutenticado usuario)) {

            throw new JwtAuthenticationException(
                    "No existe un usuario autenticado."
            );

        }

        if (usuario.getUsuarioId() == null) {

            throw new JwtAuthenticationException(
                    "El usuario autenticado no tiene un ID de usuario asociado en el token."
            );

        }

        return usuario.getUsuarioId();

    }

}
