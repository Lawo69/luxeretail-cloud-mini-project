package lk.ousl.group29.customer.dto;

import jakarta.validation.constraints.NotNull;
import lk.ousl.group29.customer.model.CustomerStatus;

public record UpdateCustomerStatusRequest(

        @NotNull(message = "Customer status is required")
        CustomerStatus status
) {
}