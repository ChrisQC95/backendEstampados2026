package mype_backend.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "despacho_eventos")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DespachoEvento {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "despacho_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private DespachoRuta despacho;

    @Column(name = "pedido_tienda_id")
    private Long pedidoTiendaId;

    @Column(name = "actor_usuario_id", nullable = false)
    private Long actorUsuarioId;

    @Column(name = "tipo_evento", nullable = false, length = 40)
    private String tipoEvento;

    @Column(name = "estado_anterior", length = 32)
    private String estadoAnterior;

    @Column(name = "estado_nuevo", nullable = false, length = 32)
    private String estadoNuevo;

    @Column(name = "detalle", length = 500)
    private String detalle;

    @Column(name = "creado_en", nullable = false, updatable = false)
    private OffsetDateTime creadoEn;

    @PrePersist
    void prePersist() { if (creadoEn == null) creadoEn = OffsetDateTime.now(); }
}
