package mype_backend.dto;

import java.math.BigDecimal;

public record TransportistaKpiDTO(
        Long conductorId,
        String nombre,
        Long entregasRealizadas,
        BigDecimal satisfaccion
) {}
