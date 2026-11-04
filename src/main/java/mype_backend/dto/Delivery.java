package mype_backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.AssertTrue;

public record Delivery(
        @NotBlank @Size(max = 255) String address,
        @Size(max = 255) String reference,
        @Size(max = 30) @Pattern(regexp = "[0-9+() \\-]*") String phone,
        @NotBlank @Size(max = 50) String zoneId,
        @NotBlank @Pattern(regexp = "\\d{6}") String ubigeo,
        @jakarta.validation.constraints.DecimalMin("-90.0") @jakarta.validation.constraints.DecimalMax("90.0") java.math.BigDecimal latitude,
        @jakarta.validation.constraints.DecimalMin("-180.0") @jakarta.validation.constraints.DecimalMax("180.0") java.math.BigDecimal longitude) {

    @AssertTrue(message = "Las coordenadas de entrega deben enviarse juntas.")
    public boolean isCoordinatePairValid() {
        return (latitude == null) == (longitude == null);
    }
}
