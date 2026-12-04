package restosoftteam.restosoft.restosoftv2.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import restosoftteam.restosoft.restosoftv2.service.IAService;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/zonas")
@RequiredArgsConstructor
public class PlanoController {

    private final IAService iaService;

    @Value("${server.url}")
    private String serverUrl;

    @PostMapping("/upload-plano")
    public ResponseEntity<?> subirYAnalizarPlano(@RequestParam("imagen") MultipartFile imagen) {
        try {

            String urlPlanoGuardado = String.format("%s/uploads/plano_temp.jpg", serverUrl);

            String jsonMesas = iaService.analizarImagenPlanoGemini(imagen);

            Map<String, Object> response = new HashMap<>();
            response.put("url", urlPlanoGuardado);
            response.put("mesasDetectadas", jsonMesas);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            return ResponseEntity.internalServerError().body("Error al procesar el plano: " + e.getMessage());
        }
    }
}