package lk.ousl.group29.order.exception;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;

public record ApiError(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        @JsonInclude(JsonInclude.Include.NON_NULL) String orderId) {
}
