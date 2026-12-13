package lk.ousl.group29.order.service;

public record DispatchRecoveryResult(int attempted, int dispatched, int failed) {
}
