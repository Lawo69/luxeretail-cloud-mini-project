package lk.ousl.group29.order.model;

import com.fasterxml.jackson.annotation.JsonIgnore;

import java.math.BigDecimal;
import java.time.Instant;

public record Order(
        String orderId,
        String productId,
        Integer quantity,
        BigDecimal unitPrice,
        BigDecimal totalPrice,
        OrderStatus status,
        Instant createdAt,
        Instant updatedAt,
        @JsonIgnore DispatchStatus dispatchStatus) {

    public Order withDispatchStatus(DispatchStatus newDispatchStatus) {
        return new Order(orderId, productId, quantity, unitPrice, totalPrice, status,
                createdAt, Instant.now(), newDispatchStatus);
    }
}
