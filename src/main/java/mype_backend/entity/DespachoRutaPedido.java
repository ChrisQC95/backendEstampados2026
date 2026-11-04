package mype_backend.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "despacho_pedidos", uniqueConstraints = @UniqueConstraint(
        name = "uq_despacho_pedido_parada", columnNames = {"despacho_id", "pedido_tienda_id"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DespachoRutaPedido {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "despacho_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private DespachoRuta despacho;

    @Column(name = "pedido_tienda_id", nullable = false)
    private Long pedidoTiendaId;

    @Column(nullable = false)
    private Integer secuencia;

    @Column(nullable = false, length = 20)
    @Builder.Default
    private String estado = "ASIGNADO";

    @Column(name = "entregado_en")
    private OffsetDateTime entregadoEn;

    @Column(name = "observacion", length = 500)
    private String observacion;

    @Column(name = "creado_en", nullable = false, updatable = false)
    private OffsetDateTime creadoEn;

    @PrePersist
    void prePersist() { if (creadoEn == null) creadoEn = OffsetDateTime.now(); }
}
