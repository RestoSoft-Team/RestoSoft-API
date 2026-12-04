package restosoftteam.restosoft.restosoftv2.websocket;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final WebSocketAuthInterceptor webSocketAuthInterceptor;

    // Orígenes del frontend permitidos. En despliegue se definen con la
    // variable de entorno RESTOSOFT_CORS_ORIGINS (la misma que usa
    // SecurityConfig para las llamadas HTTP); sin ella, los de desarrollo.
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

    public WebSocketConfig(WebSocketAuthInterceptor webSocketAuthInterceptor) {
        this.webSocketAuthInterceptor = webSocketAuthInterceptor;
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        config.enableSimpleBroker("/topic");
        config.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws-restosoft")
                // Orígenes explícitos: con "*" cualquier sitio web podía abrir un
                // WebSocket hacia la API desde el navegador del usuario.
                // En producción se configura RESTOSOFT_CORS_ORIGINS.
                .setAllowedOriginPatterns(origenesCors())
                .withSockJS();
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(webSocketAuthInterceptor);
    }
}