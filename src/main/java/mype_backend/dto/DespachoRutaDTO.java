package mype_backend.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

public record DespachoRutaDTO(
        Long id,
        String estado,
        Long vehiculoId,
        String placa,
        Long conductorId,
        String conductor,
        String origenDireccion,
        BigDecimal origenLatitud,
        BigDecimal origenLongitud,
        BigDecimal pesoTotalKg,
        Long distanciaMetros,
        Long duracionSegundos,
        String proveedorRuteo,
        String rutaGeojson,
        OffsetDateTime planificadaEn,
        OffsetDateTime inicioEn,
        OffsetDateTime finEn,
        List<Parada> paradas,
        List<Evento> eventos) {

    public record Parada(
            Long pedidoId,
            String codigo,
            Integer secuencia,
            String estado,
            String nombreCliente,
            String telefonoCliente,
            String direccion,
            String ubigeo,
            BigDecimal latitud,
            BigDecimal longitud,
            BigDecimal pesoEstimadoKg,
            String observacion,
            OffsetDateTime entregadoEn) {}

    public record Evento(
            Long id,
            Long pedidoId,
            String tipoEvento,
            String estadoAnterior,
            String estadoNuevo,
            String detalle,
            OffsetDateTime creadoEn) {}
}
