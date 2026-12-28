package lk.ousl.group29.customer.model;

import java.time.Instant;

public record Customer(
        String customerId,
        String fullName,
        String email,
        String phone,
        String shippingAddress,
        CustomerStatus status,
        Instant createdAt,
        Instant updatedAt
) {
}