package mype_backend.dto;

import java.math.BigDecimal;

public record DespachoCandidatoDTO(
        Long pedidoId,
        String codigo,
        String estadoEntrega,
        String nombreCliente,
        String telefonoCliente,
        String direccion,
        String ubigeo,
        BigDecimal latitud,
        BigDecimal longitud,
        BigDecimal pesoEstimadoKg,
        boolean elegible,
        String motivoBloqueo) {
}
