package lk.ousl.group29.inventory.model;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record Product(
        @NotBlank(message = "productId is required") String productId,
        @NotBlank(message = "productName is required") String productName,
        @NotNull(message = "price is required")
        @DecimalMin(value = "0.0", inclusive = true, message = "price must not be negative") BigDecimal price,
        @NotNull(message = "availableStock is required")
        @Min(value = 0, message = "availableStock must not be negative") Integer availableStock) {
}
