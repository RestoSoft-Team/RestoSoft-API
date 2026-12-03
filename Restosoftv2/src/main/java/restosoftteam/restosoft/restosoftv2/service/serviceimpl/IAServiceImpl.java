package restosoftteam.restosoft.restosoftv2.service.serviceimpl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;
import restosoftteam.restosoft.restosoftv2.service.IAService;

import java.util.Base64;

@Service
public class IAServiceImpl implements IAService {

    @Value("${gemini.api.key}")
    private String apiKey;

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public String analizarImagenPlanoGemini(MultipartFile archivoImagen) throws Exception {
        String base64Image = Base64.getEncoder().encodeToString(archivoImagen.getBytes());
        String mimeType = archivoImagen.getContentType();

        String[] geminiModels = {
                "gemini-3.5-flash",
                "gemini-3.1-flash-lite",
                "gemini-2.5-flash",
                "gemini-2.5-flash-lite",
                "gemini-3.1-flash"
        };

        String requestBody = """
            {
              "contents": [
                {
                  "parts": [
                    {"text": "Actúa como un experto en planos de restaurantes. Identifica las áreas/zonas principales y las mesas dentro de ellas. Calcula las coordenadas X e Y relativas a un lienzo de 800x700 píxeles. Estructura JSON estricta: [ { \\"nombreZona\\": \\"Terraza\\", \\"mesas\\": [ { \\"tipoMesa\\": \\"estándar\\", \\"posicionX\\": 150.5, \\"posicionY\\": 200.0 } ] } ]"},
                    {
                      "inline_data": {
                        "mime_type": "%s",
                        "data": "%s"
                      }
                    }
                  ]
                }
              ],
              "generationConfig": {
                "temperature": 0.3,
                "responseMimeType": "application/json"
              }
            }
            """.formatted(mimeType, base64Image);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<String> requestEntity = new HttpEntity<>(requestBody, headers);

        for (String model : geminiModels) {
            try {
                String url = "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent?key=" + apiKey;
                String response = restTemplate.postForObject(url, requestEntity, String.class);

                JsonNode root = objectMapper.readTree(response);
                return root.path("candidates").get(0).path("content").path("parts").get(0).path("text").asText().trim();

            } catch (Exception e) {
                System.err.println("Fallo con el modelo " + model + " -> " + e.getMessage());
            }
        }
        throw new RuntimeException("Error crítico: Todos los modelos de Gemini están saturados.");
    }

}