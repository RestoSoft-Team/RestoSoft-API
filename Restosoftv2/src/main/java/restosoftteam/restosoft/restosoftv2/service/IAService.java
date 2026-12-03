package restosoftteam.restosoft.restosoftv2.service;

import org.springframework.web.multipart.MultipartFile;

public interface IAService {

    String analizarImagenPlanoGemini (MultipartFile archivoImagen) throws Exception;

}
