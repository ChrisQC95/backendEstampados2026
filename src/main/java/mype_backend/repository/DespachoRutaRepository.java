package mype_backend.repository;

import mype_backend.entity.DespachoRuta;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

public interface DespachoRutaRepository extends JpaRepository<DespachoRuta, Long> {
    // Fetching both to-many collections in one join multiplies each parada by
    // the number of route events (Cartesian product), producing duplicate stops.
    @EntityGraph(attributePaths = {"paradas"})
    List<DespachoRuta> findByUsuarioIdOrderByPlanificadaEnDesc(Long usuarioId);

    @EntityGraph(attributePaths = {"paradas"})
    List<DespachoRuta> findByConductorIdOrderByPlanificadaEnDesc(Long conductorId);

    boolean existsByUsuarioIdAndVehiculoIdAndEstadoIn(Long usuarioId, Long vehiculoId, List<String> estados);

    boolean existsByUsuarioIdAndConductorIdAndEstadoIn(Long usuarioId, Long conductorId, List<String> estados);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from DespachoRuta d where d.id = :id")
    Optional<DespachoRuta> findByIdForUpdate(@Param("id") Long id);
}
