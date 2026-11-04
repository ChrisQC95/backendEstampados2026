package mype_backend.repository;

import mype_backend.entity.DespachoRutaPedido;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.List;

public interface DespachoRutaPedidoRepository extends JpaRepository<DespachoRutaPedido, Long> {
    @Query(value = "select count(distinct dp.pedido_tienda_id) from despacho_pedidos dp join despachos d on d.id = dp.despacho_id where d.conductor_id = :conductorId and upper(dp.estado) = 'ENTREGADO'", nativeQuery = true)
    Long contarEntregas(@Param("conductorId") Long conductorId);

    @Query(value = "select avg(c.puntuacion) from pedido_entrega_calificaciones c where exists (select 1 from despacho_pedidos dp join despachos d on d.id = dp.despacho_id where dp.pedido_tienda_id = c.pedido_tienda_id and d.conductor_id = :conductorId and upper(dp.estado) = 'ENTREGADO')", nativeQuery = true)
    BigDecimal promedioSatisfaccion(@Param("conductorId") Long conductorId);

    List<DespachoRutaPedido> findByPedidoTiendaIdAndEstadoIgnoreCaseOrderByEntregadoEnDesc(Long pedidoTiendaId, String estado);
}
