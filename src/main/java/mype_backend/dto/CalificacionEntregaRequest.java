package mype_backend.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record CalificacionEntregaRequest(
        @Min(1) @Max(5) Integer puntuacion,
        @Size(max = 1000) String comentario) {
}
