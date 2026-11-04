package mype_backend.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record DespachoPlanRequest(
        @NotNull Long vehiculoId,
        @NotNull Long conductorId,
        @NotEmpty @Size(max = 50) List<@NotNull Long> pedidoIds,
        @NotBlank @Size(max = 255) String origenDireccion,
        @NotNull @DecimalMin("-90.0") @DecimalMax("90.0") BigDecimal origenLatitud,
        @NotNull @DecimalMin("-180.0") @DecimalMax("180.0") BigDecimal origenLongitud) {
}
