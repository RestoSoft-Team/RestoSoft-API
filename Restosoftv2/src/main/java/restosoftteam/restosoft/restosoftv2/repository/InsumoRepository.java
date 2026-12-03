package restosoftteam.restosoft.restosoftv2.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import restosoftteam.restosoft.restosoftv2.model.Insumo;

import java.util.List;
import java.util.Optional;

public interface InsumoRepository extends JpaRepository <Insumo, Integer> {

    boolean existsByNombreAndEmpresaId(String nombre, Integer idEmpresa);

    Optional<Insumo> findByIdAndEmpresaId (Integer id, Integer IdEmpresa);

    @Query("SELECT i FROM Insumo i LEFT JOIN FETCH i.proveedores JOIN FETCH i.empresa WHERE i.empresa.id = :idEmpresa")
    List<Insumo> findAllByEmpresaId(Integer idEmpresa);

    /**
     * Carga el insumo con lock pesimista para operaciones de stock:
     * evita que movimientos concurrentes pierdan actualizaciones
     * (read-modify-write sin lock corrompía el stock).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM Insumo i WHERE i.id = :id AND i.empresa.id = :idEmpresa")
    Optional<Insumo> findByIdAndEmpresaIdForUpdate(@Param("id") Integer id, @Param("idEmpresa") Integer idEmpresa);


}