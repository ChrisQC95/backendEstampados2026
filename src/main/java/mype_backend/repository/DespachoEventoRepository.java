package mype_backend.repository;

import mype_backend.entity.DespachoEvento;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DespachoEventoRepository extends JpaRepository<DespachoEvento, Long> {
    List<DespachoEvento> findByDespachoIdOrderByCreadoEnAsc(Long despachoId);
}
