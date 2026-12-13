package lk.ousl.group29.worker.service;

public record ProcessingOutcome(String orderId, boolean duplicate) {
}
