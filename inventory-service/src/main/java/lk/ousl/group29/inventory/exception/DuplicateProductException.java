package lk.ousl.group29.inventory.exception;

public class DuplicateProductException extends RuntimeException {

    public DuplicateProductException(String productId) {
        super("Product already exists: " + productId);
    }
}
