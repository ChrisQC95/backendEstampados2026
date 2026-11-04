package mype_backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DespachoEstadoRequest(
        @NotBlank String estado,
        @Size(max = 500) String observacion,
        @Size(max = 12) String codigoConformidad) {
}
