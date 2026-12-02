package mype_backend.dto;

public record SatisfaccionPorPeriodoDTO(
        String periodo,
        Long puntuacionTotal,
        Long cantidadCalificaciones
) {}
