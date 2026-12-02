package mype_backend.dto;

public record IncidenciasPorPeriodoDTO(
        String periodo,
        Long pedidosConIncidencia,
        Long pedidosReprogramados
) {}
