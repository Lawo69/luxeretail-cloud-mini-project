package lk.ousl.group29.order.model;

import java.math.BigDecimal;

public record ProductSnapshot(String productId, BigDecimal price, int availableStock) {
}
