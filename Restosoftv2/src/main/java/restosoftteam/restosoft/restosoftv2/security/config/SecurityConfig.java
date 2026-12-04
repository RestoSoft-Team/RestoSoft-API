package restosoftteam.restosoft.restosoftv2.security.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import restosoftteam.restosoft.restosoftv2.security.filter.JwtAuthenticationFilter;

import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
    }

    // Orígenes del frontend permitidos para CORS, separados por coma y SIN
    // barra final. En despliegue se definen con la variable de entorno
    // RESTOSOFT_CORS_ORIGINS sin tocar código (Docker, Render, etc.):
    //   RESTOSOFT_CORS_ORIGINS=https://restosoft.vercel.app,http://localhost:5500
    // Sin la variable (desarrollo local) quedan los orígenes de siempre.
    private static final List<String> ORIGENES_POR_DEFECTO = List.of(
            "http://127.0.0.1:5500", "http://localhost:5500",
            "http://127.0.0.1:5501", "http://localhost:5501",
            "http://127.0.0.1:3000", "http://localhost:3000"
    );

    @Value("${restosoft.cors.origins:}")
    private String corsOrigins;

    private List<String> origenesCors() {
        if (corsOrigins == null || corsOrigins.isBlank()) {
            return ORIGENES_POR_DEFECTO;
        }
        return Arrays.stream(corsOrigins.split(","))
                .map(String::trim)
                .filter(origen -> !origen.isEmpty())
                .toList();
    }

    // 1. CONFIGURACIÓN CORS GLOBAL (Para que VS Code Live Server funcione)
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();

        // Los orígenes NO llevan slash final (con "/" nunca coinciden).
        // En producción se configura la variable RESTOSOFT_CORS_ORIGINS
        // (ver arriba); sin ella valen los orígenes de desarrollo.
        configuration.setAllowedOrigins(origenesCors());

        // Permitir todos los métodos (GET, POST, PUT, DELETE, OPTIONS)
        configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));

        // Permitir todos los headers (incluidos Authorization y Content-Type)
        configuration.setAllowedHeaders(List.of("*"));

        // Permitir el envío de credenciales (tokens)
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration); // Aplicar a toda la API
        return source;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {

        http
                .csrf(csrf -> csrf.disable())
                // 2. USAR LA CONFIGURACIÓN CORS QUE ACABAMOS DE CREAR
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )
                .authorizeHttpRequests(auth -> auth

                        // 3. AUTH PÚBLICO
                        // (se retiró "/api/auth/register": endpoint que no existe;
                        //  el registro real es /api/registro/wizard-completo)
                        .requestMatchers(
                                "/api/auth/login",
                                "/api/auth/configuracion",
                                "/api/auth/cliente",
                                "/api/configuracion/empresa/{nombreEmpresa}"
                        ).permitAll()

                        // 4. REGISTRO DE EMPRESAS (wizard) Y WEBHOOK DE PAGOS ePayco
                        //    (server-to-server, llega sin JWT; se valida contra ePayco)
                        .requestMatchers("/api/registro/**").permitAll()
                        .requestMatchers("/api/pagos/confirmacion").permitAll()

                        // 5. ANÁLISIS DE PLANO CON IA: el wizard de registro público
                        //    sube el plano ANTES de existir token; la función privada
                        //    del frontend ya envía Bearer token para el resto de casos.
                        .requestMatchers("/api/zonas/upload-plano").permitAll()

                        // 5. SWAGGER PÚBLICO (proteger en producción si expone datos sensibles)
                        .requestMatchers(
                                "/swagger-ui/**",
                                "/swagger-ui.html",
                                "/v3/api-docs/**"
                        ).permitAll()

                        .requestMatchers("/ws-restosoft/**").permitAll()

                        .requestMatchers("/uploads/**").permitAll()

                        // 6. AUTORREGISTRO DE CLIENTES (público)
                        .requestMatchers(HttpMethod.POST,
                                "/api/usuarios/clientes",
                                "/api/usuarios/clientes/{idEmpresa}").permitAll()

                        // 7. PERFIL PROPIO: cualquier usuario autenticado
                        .requestMatchers("/api/usuarios/me").authenticated()

                        // 8. GESTIÓN DE USUARIOS: solo ADMINISTRADOR
                        //    (crear/editar/eliminar empleados y clientes; antes el POST era público)
                        .requestMatchers(HttpMethod.POST, "/api/usuarios/empleados").hasRole("ADMINISTRADOR")
                        .requestMatchers(HttpMethod.PUT, "/api/usuarios/**").hasRole("ADMINISTRADOR")
                        .requestMatchers(HttpMethod.DELETE, "/api/usuarios/**").hasRole("ADMINISTRADOR")
                        .requestMatchers(HttpMethod.PATCH, "/api/usuarios/**").hasRole("ADMINISTRADOR")

                        // 9. MÓDULOS ADMINISTRATIVOS: solo ADMINISTRADOR
                        .requestMatchers("/api/empresa/**").hasRole("ADMINISTRADOR")
                        .requestMatchers("/api/roles/**").hasRole("ADMINISTRADOR")
                        .requestMatchers("/api/reportes/**").hasRole("ADMINISTRADOR")

                        // 10. ASISTENCIA
                        //     - /marcar queda público: es el kiosco por código de barras (carnet)
                        //     - entrada/salida/listado exigen sesión (antes todo era público)
                        .requestMatchers("/api/asistencias/marcar").permitAll()
                        .requestMatchers("/api/asistencias/**").authenticated()

                        // 11. PREFLIGHT DE CORS
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()

                        // 12. TODO LO DEMÁS REQUIERE AUTENTICACIÓN
                        .anyRequest().authenticated()

                )
                .addFilterBefore(
                        jwtAuthenticationFilter,
                        UsernamePasswordAuthenticationFilter.class
                );

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

}
