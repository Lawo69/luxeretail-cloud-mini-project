package lk.ousl.group29.worker.exception;

public class InvalidOrderMessageException extends RuntimeException {
    public InvalidOrderMessageException(String message) {
        super(message);
    }

    public InvalidOrderMessageException(String message, Throwable cause) {
        super(message, cause);
    }
}
