package restosoftteam.restosoft.restosoftv2.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MarcarAsistenciaRequest {

    @NotBlank(message = "El código de barras es obligatorio.")
    @Size(max = 64, message = "El código de barras no puede superar 64 caracteres.")
    private String codigoBarras;

    @NotNull(message = "La empresa es obligatoria.")
    private Integer idEmpresa;
}