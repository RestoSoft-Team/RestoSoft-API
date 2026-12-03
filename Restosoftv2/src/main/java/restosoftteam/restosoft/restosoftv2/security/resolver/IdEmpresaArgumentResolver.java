package restosoftteam.restosoft.restosoftv2.security.resolver;

import org.springframework.core.MethodParameter;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import restosoftteam.restosoft.restosoftv2.security.annotation.IdEmpresa;
import restosoftteam.restosoft.restosoftv2.security.exception.JwtAuthenticationException;
import restosoftteam.restosoft.restosoftv2.security.model.UsuarioAutenticado;

/**
 * Resuelve el idEmpresa EXCLUSIVAMENTE desde el JWT.
 * No se aceptan headers enviados por el cliente ("idempresa"): eso permitía
 * suplantar la empresa y acceder a datos de terceros (fuga multi-tenant).
 */
@Component
public class IdEmpresaArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(IdEmpresa.class)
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

        if (usuario.getEmpresaId() == null) {

            throw new JwtAuthenticationException(
                    "El usuario autenticado no tiene una empresa asociada en el token."
            );

        }

        return usuario.getEmpresaId();

    }

}
