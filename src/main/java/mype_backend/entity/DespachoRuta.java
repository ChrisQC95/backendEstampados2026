package mype_backend.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "despachos")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DespachoRuta {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Column(name = "vehiculo_id", nullable = false)
    private Long vehiculoId;

    @Column(name = "conductor_id", nullable = false)
    private Long conductorId;

    @Column(nullable = false, length = 20)
    @Builder.Default
    private String estado = "PLANIFICADA";

    @Column(name = "origen_direccion", nullable = false, length = 255)
    private String origenDireccion;

    @Column(name = "origen_latitud", nullable = false, precision = 9, scale = 6)
    private BigDecimal origenLatitud;

    @Column(name = "origen_longitud", nullable = false, precision = 9, scale = 6)
    private BigDecimal origenLongitud;

    @Column(name = "peso_total_kg", nullable = false, precision = 12, scale = 3)
    private BigDecimal pesoTotalKg;

    @Column(name = "distancia_metros", nullable = false)
    private Long distanciaMetros;

    @Column(name = "duracion_segundos", nullable = false)
    private Long duracionSegundos;

    @Column(name = "ruta_geojson", nullable = false, columnDefinition = "text")
    private String rutaGeojson;

    @Column(name = "proveedor_ruteo", nullable = false, length = 40)
    @Builder.Default
    private String proveedorRuteo = "OSRM";

    @Column(name = "planificada_en", nullable = false)
    private OffsetDateTime planificadaEn;

    @Column(name = "inicio_en")
    private OffsetDateTime inicioEn;

    @Column(name = "fin_en")
    private OffsetDateTime finEn;

    @Column(name = "creado_en", nullable = false, updatable = false)
    private OffsetDateTime creadoEn;

    @Column(name = "actualizado_en", nullable = false)
    private OffsetDateTime actualizadoEn;

    @OneToMany(mappedBy = "despacho", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("secuencia ASC")
    @Builder.Default
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private List<DespachoRutaPedido> paradas = new ArrayList<>();

    @OneToMany(mappedBy = "despacho", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("creadoEn ASC")
    @Builder.Default
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Set<DespachoEvento> eventos = new LinkedHashSet<>();

    public void agregarParada(DespachoRutaPedido parada) {
        paradas.add(parada);
        parada.setDespacho(this);
    }

    public void registrarEvento(DespachoEvento evento) {
        eventos.add(evento);
        evento.setDespacho(this);
    }

    @PrePersist
    void prePersist() {
        OffsetDateTime now = OffsetDateTime.now();
        if (planificadaEn == null) planificadaEn = now;
        if (creadoEn == null) creadoEn = now;
        if (actualizadoEn == null) actualizadoEn = now;
    }

    @PreUpdate
    void preUpdate() { actualizadoEn = OffsetDateTime.now(); }
}
