package lk.ousl.group29.order.exception;

public class OrderInfrastructureException extends RuntimeException {
    public OrderInfrastructureException(String message, Throwable cause) {
        super(message, cause);
    }

    public OrderInfrastructureException(String message) {
        super(message);
    }
}
