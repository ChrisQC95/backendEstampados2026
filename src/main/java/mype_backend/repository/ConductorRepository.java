package mype_backend.repository;

import mype_backend.entity.Conductor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface ConductorRepository extends JpaRepository<Conductor, Long> {
    List<Conductor> findByUsuarioId(Long usuarioId);
    Optional<Conductor> findByTransportistaUsuarioId(Long transportistaUsuarioId);
    boolean existsByTransportistaUsuarioIdAndIdNot(Long transportistaUsuarioId, Long id);
}
