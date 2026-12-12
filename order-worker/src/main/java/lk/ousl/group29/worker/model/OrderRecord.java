package lk.ousl.group29.worker.model;

import java.time.Instant;

public record OrderRecord(
        String orderId,
        String productId,
        Integer quantity,
        OrderStatus status,
        Instant updatedAt) {
}
