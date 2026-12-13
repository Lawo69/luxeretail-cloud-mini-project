package lk.ousl.group29.order.exception;

public class OrderDispatchException extends RuntimeException {
    private final String orderId;

    public OrderDispatchException(String orderId, Throwable cause) {
        super("Order was reserved but message dispatch is pending. Order ID: " + orderId, cause);
        this.orderId = orderId;
    }

    public String getOrderId() {
        return orderId;
    }
}
