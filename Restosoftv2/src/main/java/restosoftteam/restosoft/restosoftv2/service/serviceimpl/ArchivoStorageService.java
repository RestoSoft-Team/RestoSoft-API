package restosoftteam.restosoft.restosoftv2.service.serviceimpl;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import restosoftteam.restosoft.restosoftv2.exception.ValorInconsistenteException;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Set;
import java.util.UUID;

@Service
public class ArchivoStorageService {

    /** Solo se aceptan imágenes: evita subir .html/.js/.jsp ejecutables desde /uploads. */
    private static final Set<String> EXTENSIONES_PERMITIDAS = Set.of("jpg", "jpeg", "png", "gif", "webp");

    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    public String guardarImagen(MultipartFile archivo) throws IOException {

        if (archivo.isEmpty()) {
            return null;
        }

        String nombreOriginal = archivo.getOriginalFilename();
        String extension = obtenerExtensionSegura(nombreOriginal);

        if (extension == null || !EXTENSIONES_PERMITIDAS.contains(extension)) {
            throw new ValorInconsistenteException(
                    "Solo se permiten imágenes en formato jpg, jpeg, png, gif o webp.");
        }

        Path directorio = Paths.get(uploadDir).toAbsolutePath().normalize();
        Files.createDirectories(directorio);

        // Aplanar el nombre del archivo: el originalFilename puede contener
        // "../" (path traversal que permitía escribir FUERA del directorio uploads).
        String nombreSinRuta = nombreOriginal == null || nombreOriginal.isBlank()
                ? "imagen"
                : Paths.get(nombreOriginal).getFileName().toString();

        String nombreLimpio = nombreSinRuta.replaceAll("[^A-Za-z0-9._-]", "_")
                .replaceAll("\\.[^.]*$", ""); // sin extensión original

        String nombreUnico = UUID.randomUUID() + "_" + nombreLimpio + "." + extension;

        Path destino = directorio.resolve(nombreUnico).normalize();

        // Doble verificación: el destino debe quedar DENTRO del directorio de subidas
        if (!destino.startsWith(directorio)) {
            throw new ValorInconsistenteException("Nombre de archivo inválido.");
        }

        archivo.transferTo(destino.toFile());

        String baseUrl = ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString();

        return baseUrl + "/uploads/" + nombreUnico;

    }

    public void eliminarImagen(String rutaImagen) {
        if (rutaImagen == null || rutaImagen.isEmpty()) {
            return;
        }

        try {
            String nombreArchivo = rutaImagen.replace("/uploads/", "");

            Path directorio = Paths.get(uploadDir).toAbsolutePath().normalize();
            Path ruta = directorio.resolve(nombreArchivo).normalize();

            // El archivo a eliminar debe quedar DENTRO del directorio de subidas
            if (!ruta.startsWith(directorio)) {
                return;
            }

            File archivo = ruta.toFile();

            if (archivo.exists()) {
                archivo.delete();
            }
        } catch (Exception e) {
            System.err.println("Error al eliminar la imagen: " + e.getMessage());
        }
    }

    private String obtenerExtensionSegura(String nombreArchivo) {
        if (nombreArchivo == null) return null;
        int idx = nombreArchivo.lastIndexOf('.');
        if (idx < 0 || idx == nombreArchivo.length() - 1) return null;
        return nombreArchivo.substring(idx + 1).toLowerCase();
    }
}
