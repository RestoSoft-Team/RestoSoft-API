import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class SelfPingTask {

    private static final Logger log = LoggerFactory.getLogger(SelfPingTask.class);
    private final RestClient restClient = RestClient.create();

    @Value("${server.url}")
    private String serverUrl;

    @Scheduled(fixedRate = 14 * 60 * 1000)
    public void selfPing() {
        try {
            ResponseEntity<Void> response = restClient.get()
                    .uri(serverUrl)
                    .retrieve()
                    .toBodilessEntity();

            log.info("Self-ping exitoso: Código {}", response.getStatusCode().value());
        } catch (Exception e) {
            log.error("Error en el self-ping: {}", e.getMessage());
        }
    }
}
