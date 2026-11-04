package mype_backend.repository;

import mype_backend.entity.PedidoEntregaCalificacion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PedidoEntregaCalificacionRepository extends JpaRepository<PedidoEntregaCalificacion, Long> {
    Optional<PedidoEntregaCalificacion> findByPedidoId(Long pedidoId);
}
