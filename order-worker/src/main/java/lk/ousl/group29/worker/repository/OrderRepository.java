package lk.ousl.group29.worker.repository;

import lk.ousl.group29.worker.model.ConfirmationResult;
import lk.ousl.group29.worker.model.OrderRecord;

import java.time.Instant;
import java.util.Optional;

public interface OrderRepository {
    Optional<OrderRecord> findById(String orderId);

    ConfirmationResult confirmPendingOrder(String orderId, Instant updatedAt);
}
