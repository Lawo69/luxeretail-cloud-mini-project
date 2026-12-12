package lk.ousl.group29.worker.model;

public record OrderMessage(String orderId, String productId, Integer quantity) {
}
