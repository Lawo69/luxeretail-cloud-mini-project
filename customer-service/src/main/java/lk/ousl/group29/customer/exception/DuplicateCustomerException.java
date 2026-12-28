package lk.ousl.group29.customer.exception;

public class DuplicateCustomerException extends RuntimeException {

    public DuplicateCustomerException() {
        super("A customer with this email already exists");
    }
}