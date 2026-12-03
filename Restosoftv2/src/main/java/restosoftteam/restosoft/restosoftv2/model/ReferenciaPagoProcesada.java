package restosoftteam.restosoft.restosoftv2.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Registro de referencias de pago ePayco ya confirmadas.
 * Garantiza idempotencia del webhook: una misma referencia (x_ref_payco)
 * solo puede confirmar un pago una vez (evita replay de la confirmación).
 * La tabla se crea automáticamente con ddl-auto=update.
 */
@Getter
@Setter
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "referencia_pago_procesada", schema = "restosoft_v2")
public class ReferenciaPagoProcesada {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Integer id;

    @Column(name = "ref_payco", nullable = false, unique = true, length = 255)
    private String refPayco;

    @Column(name = "id_pedido")
    private Integer idPedido;

    @Column(name = "monto")
    private Double monto;

    @Column(name = "fecha_confirmacion")
    private LocalDateTime fechaConfirmacion;

}
