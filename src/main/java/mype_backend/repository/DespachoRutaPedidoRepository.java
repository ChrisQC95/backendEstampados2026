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

    @Query(value = """
            WITH pedidos_entregados AS (
                SELECT dp.pedido_tienda_id,
                       min(dp.entregado_en AT TIME ZONE 'America/Lima') AS fecha_entrega
                FROM despacho_pedidos dp
                JOIN despachos d ON d.id = dp.despacho_id
                WHERE d.usuario_id = :usuarioId
                  AND upper(dp.estado) = 'ENTREGADO'
                GROUP BY dp.pedido_tienda_id
            )
            SELECT CASE
                       WHEN fecha_entrega IS NULL THEN 'Sin fecha'
                       ELSE to_char(date_trunc('month', fecha_entrega), 'YYYY-MM')
                   END AS periodo,
                   count(*) AS cantidad_entregas
            FROM pedidos_entregados
            GROUP BY CASE
                         WHEN fecha_entrega IS NULL THEN 'Sin fecha'
                         ELSE to_char(date_trunc('month', fecha_entrega), 'YYYY-MM')
                     END,
                     date_trunc('month', fecha_entrega)
            ORDER BY date_trunc('month', fecha_entrega) NULLS LAST
            """, nativeQuery = true)
    List<Object[]> resumirEntregasPorPeriodo(@Param("usuarioId") Long usuarioId);

    @Query(value = """
            SELECT to_char(
                       date_trunc('month', c.calificada_en AT TIME ZONE 'America/Lima'),
                       'YYYY-MM'
                   ) AS periodo,
                   sum(c.puntuacion) AS puntuacion_total,
                   count(*) AS cantidad_calificaciones
            FROM pedido_entrega_calificaciones c
            WHERE EXISTS (
                SELECT 1
                FROM despacho_pedidos dp
                JOIN despachos d ON d.id = dp.despacho_id
                WHERE dp.pedido_tienda_id = c.pedido_tienda_id
                  AND d.usuario_id = :usuarioId
                  AND upper(dp.estado) = 'ENTREGADO'
            )
            GROUP BY date_trunc('month', c.calificada_en AT TIME ZONE 'America/Lima')
            ORDER BY date_trunc('month', c.calificada_en AT TIME ZONE 'America/Lima')
            """, nativeQuery = true)
    List<Object[]> resumirSatisfaccionPorPeriodo(@Param("usuarioId") Long usuarioId);

    @Query(value = """
            SELECT to_char(
                       date_trunc('month', e.creado_en AT TIME ZONE 'America/Lima'),
                       'YYYY-MM'
                   ) AS periodo,
                   count(DISTINCT e.pedido_tienda_id)
                       FILTER (WHERE upper(e.estado_nuevo) = 'INCIDENCIA') AS pedidos_con_incidencia,
                   count(DISTINCT e.pedido_tienda_id)
                       FILTER (WHERE upper(e.estado_nuevo) = 'REPROGRAMADO') AS pedidos_reprogramados
            FROM despacho_eventos e
            JOIN despachos d ON d.id = e.despacho_id
            WHERE d.usuario_id = :usuarioId
              AND upper(e.tipo_evento) = 'ESTADO_PARADA'
              AND e.pedido_tienda_id IS NOT NULL
              AND upper(e.estado_nuevo) IN ('INCIDENCIA', 'REPROGRAMADO')
            GROUP BY date_trunc('month', e.creado_en AT TIME ZONE 'America/Lima')
            ORDER BY date_trunc('month', e.creado_en AT TIME ZONE 'America/Lima')
            """, nativeQuery = true)
    List<Object[]> resumirExcepcionesPorPeriodo(@Param("usuarioId") Long usuarioId);

    @Query(value = """
            SELECT count(DISTINCT dp.pedido_tienda_id) AS pedidos_asignados,
                   count(DISTINCT e.pedido_tienda_id)
                       FILTER (WHERE upper(e.estado_nuevo) = 'INCIDENCIA') AS pedidos_con_incidencia,
                   count(DISTINCT e.pedido_tienda_id)
                       FILTER (WHERE upper(e.estado_nuevo) = 'REPROGRAMADO') AS pedidos_reprogramados
            FROM despacho_pedidos dp
            JOIN despachos d ON d.id = dp.despacho_id
            LEFT JOIN despacho_eventos e
                ON e.despacho_id = dp.despacho_id
               AND e.pedido_tienda_id = dp.pedido_tienda_id
               AND upper(e.tipo_evento) = 'ESTADO_PARADA'
               AND upper(e.estado_nuevo) IN ('INCIDENCIA', 'REPROGRAMADO')
            WHERE d.usuario_id = :usuarioId
            """, nativeQuery = true)
    List<Object[]> resumirPedidosConExcepciones(@Param("usuarioId") Long usuarioId);

    List<DespachoRutaPedido> findByPedidoTiendaIdAndEstadoIgnoreCaseOrderByEntregadoEnDesc(Long pedidoTiendaId, String estado);
}
