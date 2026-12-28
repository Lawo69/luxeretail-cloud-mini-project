package lk.ousl.group29.customer.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateCustomerRequest(

        @NotBlank(message = "Full name is required")
        @Size(max = 100)
        String fullName,

        @NotBlank(message = "Email is required")
        @Email(message = "Invalid email address")
        @Size(max = 254)
        String email,

        @Size(max = 20)
        @Pattern(
                regexp = "^\\+?[0-9 ()-]{7,20}$",
                message = "Invalid phone number"
        )
        String phone,

        @Size(max = 500)
        String shippingAddress
) {
}