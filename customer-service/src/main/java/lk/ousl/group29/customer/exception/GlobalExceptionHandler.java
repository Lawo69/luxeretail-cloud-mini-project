package lk.ousl.group29.customer.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(CustomerNotFoundException.class)
    public ResponseEntity<ApiError> handleNotFound(
            CustomerNotFoundException exception,
            HttpServletRequest request) {

        return response(
                HttpStatus.NOT_FOUND,
                exception.getMessage(),
                request
        );
    }
    @ExceptionHandler(ResponseStatusException.class)
public ResponseEntity<ApiError> handleResponseStatus(
        ResponseStatusException exception,
        HttpServletRequest request) {

    return response(
            HttpStatus.valueOf(exception.getStatusCode().value()),
            exception.getReason(),
            request
    );
}

    @ExceptionHandler(DuplicateCustomerException.class)
    public ResponseEntity<ApiError> handleDuplicate(
            DuplicateCustomerException exception,
            HttpServletRequest request) {

        return response(
                HttpStatus.CONFLICT,
                exception.getMessage(),
                request
        );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(
            MethodArgumentNotValidException exception,
            HttpServletRequest request) {

        String message = exception.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(error -> error.getField() + ": "
                        + error.getDefaultMessage())
                .distinct()
                .sorted()
                .collect(Collectors.joining(", "));

        return response(
                HttpStatus.BAD_REQUEST,
                message,
                request
        );
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleInvalidJson(
            HttpMessageNotReadableException exception,
            HttpServletRequest request) {

        return response(
                HttpStatus.BAD_REQUEST,
                "Invalid request JSON",
                request
        );
    }

    @ExceptionHandler(CustomerRepositoryException.class)
    public ResponseEntity<ApiError> handleRepository(
            CustomerRepositoryException exception,
            HttpServletRequest request) {

        return response(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Customer data is temporarily unavailable",
                request
        );
    }

    private ResponseEntity<ApiError> response(
            HttpStatus status,
            String message,
            HttpServletRequest request) {

        ApiError error = new ApiError(
                Instant.now(),
                status.value(),
                status.getReasonPhrase(),
                message,
                request.getRequestURI()
        );

        return ResponseEntity.status(status).body(error);
    }
}