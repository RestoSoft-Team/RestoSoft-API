package restosoftteam.restosoft.restosoftv2.exception;

/**
 * Se lanza cuando una IP (o clave de cliente) supera el máximo de peticiones
 * permitidas en la ventana de tiempo configurada. Responde 429 Too Many Requests.
 */
public class DemasiadasPeticionesException extends RuntimeException {

    public DemasiadasPeticionesException(String message) {
        super(message);
    }
}
