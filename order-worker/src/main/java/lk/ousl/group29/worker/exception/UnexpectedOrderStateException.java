package lk.ousl.group29.worker.exception;

public class UnexpectedOrderStateException extends RuntimeException {
    public UnexpectedOrderStateException(String orderId, String status) {
        super("Order " + orderId + " cannot be processed in status " + status);
    }
}
