package restosoftteam.restosoft.restosoftv2.security.ratelimit;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import restosoftteam.restosoft.restosoftv2.exception.DemasiadasPeticionesException;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limitador de peticiones en memoria (ventana deslizante por clave).
 *
 * Protege los endpoints públicos (login, wizard de registro, kiosco de
 * asistencia) contra fuerza bruta y creación en masa de empresas:
 * antes eran abiertos y sin límite de intentos.
 *
 * Es en memoria: si la API corre en varias instancias, cada una cuenta por
 * separado (suficiente como primera barrera). Para producción distribuida
 * se puede sustituir por Redis sin cambiar la interfaz del método validar().
 */
@Service
public class RateLimiterService {

    /** Tope de claves en memoria antes de disparar limpieza. */
    private static final int MAX_CLAVES = 50_000;

    private final Map<String, Deque<Instant>> peticionesPorClave = new ConcurrentHashMap<>();

    /**
     * Valida que la clave no supere maxPeticiones dentro de la ventana.
     * Lanza DemasiadasPeticionesException (→ HTTP 429) si excede el límite.
     */
    public void validar(String clave, int maxPeticiones, Duration ventana) {

        Instant ahora = Instant.now();
        Instant limite = ahora.minus(ventana);

        Deque<Instant> marcas = peticionesPorClave.computeIfAbsent(clave, k -> new ArrayDeque<>());

        synchronized (marcas) {

            while (!marcas.isEmpty() && marcas.peekFirst().isBefore(limite)) {
                marcas.removeFirst();
            }

            if (marcas.size() >= maxPeticiones) {
                throw new DemasiadasPeticionesException(
                        "Demasiadas peticiones. Espera un momento e inténtalo de nuevo.");
            }

            marcas.addLast(ahora);
        }

        limpiarSiSobrecargado(limite);
    }

    /** Limpieza oportunista: evita crecer sin límite cuando pasan IPs distintas. */
    private void limpiarSiSobrecargado(Instant limite) {

        if (peticionesPorClave.size() <= MAX_CLAVES) {
            return;
        }

        Iterator<Map.Entry<String, Deque<Instant>>> it =
                peticionesPorClave.entrySet().iterator();

        while (it.hasNext() && peticionesPorClave.size() > MAX_CLAVES / 2) {

            Map.Entry<String, Deque<Instant>> entry = it.next();
            Deque<Instant> marcas = entry.getValue();

            synchronized (marcas) {
                if (marcas.isEmpty() || marcas.peekLast().isBefore(limite)) {
                    it.remove();
                }
            }
        }
    }

    /**
     * Clave de cliente para el límite: primer salto de X-Forwarded-For si hay
     * proxy delante, o la IP remota directa.
     */
    public static String ipCliente(HttpServletRequest request) {

        String forwarded = request.getHeader("X-Forwarded-For");

        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }

        return request.getRemoteAddr();
    }
}
