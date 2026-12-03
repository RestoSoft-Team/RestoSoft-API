package restosoftteam.restosoft.restosoftv2.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import restosoftteam.restosoft.restosoftv2.model.ReferenciaPagoProcesada;

public interface ReferenciaPagoProcesadaRepository extends JpaRepository<ReferenciaPagoProcesada, Integer> {

    boolean existsByRefPaycoIgnoreCase(String refPayco);

}
