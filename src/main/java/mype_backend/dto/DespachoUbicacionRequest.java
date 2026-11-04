package mype_backend.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record DespachoUbicacionRequest(
        @NotBlank @Size(max = 255) String direccion,
        @NotBlank @Pattern(regexp = "\\d{6}") String ubigeo,
        @Size(max = 255) String referencia,
        @DecimalMin("-90.0") @DecimalMax("90.0") BigDecimal latitud,
        @DecimalMin("-180.0") @DecimalMax("180.0") BigDecimal longitud) {
}
