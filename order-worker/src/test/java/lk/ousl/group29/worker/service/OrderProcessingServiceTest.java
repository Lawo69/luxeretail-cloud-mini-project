package lk.ousl.group29.worker.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lk.ousl.group29.worker.config.WorkerConfiguration;
import lk.ousl.group29.worker.exception.InvalidOrderMessageException;
import lk.ousl.group29.worker.exception.OrderNotFoundException;
import lk.ousl.group29.worker.exception.WorkerInfrastructureException;
import lk.ousl.group29.worker.model.ConfirmationResult;
import lk.ousl.group29.worker.model.OrderRecord;
import lk.ousl.group29.worker.model.OrderStatus;
import lk.ousl.group29.worker.repository.OrderRepository;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderProcessingServiceTest {

    private final ObjectMapper objectMapper = WorkerConfiguration.objectMapper();

    @Test
    void successfullyProcessesPendingOrder() {
        TestOrderRepository repository = pendingRepository();

        ProcessingOutcome outcome = service(repository).process(validMessage());

        assertFalse(outcome.duplicate());
        assertEquals(1, repository.confirmationUpdates.get());
    }

    @Test
    void updatesOrderStatusToConfirmed() {
        TestOrderRepository repository = pendingRepository();

        service(repository).process(validMessage());

        assertEquals(OrderStatus.CONFIRMED, repository.order.get().status());
    }

    @Test
    void treatsConfirmedOrderAsIdempotentDuplicate() {
        TestOrderRepository repository = new TestOrderRepository(order(OrderStatus.CONFIRMED));

        ProcessingOutcome outcome = service(repository).process(validMessage());

        assertTrue(outcome.duplicate());
        assertEquals(0, repository.confirmationUpdates.get());
    }

    @Test
    void duplicateProcessingNeverDeductsInventory() {
        TestOrderRepository repository = pendingRepository();
        OrderProcessingService service = service(repository);

        service.process(validMessage());
        service.process(validMessage());

        assertEquals(0, repository.inventoryDeductions.get());
        assertEquals(1, repository.confirmationUpdates.get());
    }

    @Test
    void rejectsNonexistentOrder() {
        TestOrderRepository repository = new TestOrderRepository(null);

        assertThrows(OrderNotFoundException.class, () -> service(repository).process(validMessage()));
    }

    @Test
    void rejectsMalformedJson() {
        assertThrows(InvalidOrderMessageException.class,
                () -> service(pendingRepository()).process("{not-json}"));
    }

    @Test
    void rejectsMissingOrderId() {
        assertThrows(InvalidOrderMessageException.class,
                () -> service(pendingRepository()).process("{\"productId\":\"P001\",\"quantity\":2}"));
    }

    @Test
    void propagatesTemporaryRepositoryFailure() {
        TestOrderRepository repository = pendingRepository();
        repository.failReads = true;

        assertThrows(WorkerInfrastructureException.class,
                () -> service(repository).process(validMessage()));
    }

    @Test
    void concurrentConditionalConflictIsAnIdempotentSuccess() throws Exception {
        BarrierOrderRepository repository = new BarrierOrderRepository(order(OrderStatus.PENDING));
        OrderProcessingService service = service(repository);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<ProcessingOutcome> first = executor.submit(() -> service.process(validMessage()));
            Future<ProcessingOutcome> second = executor.submit(() -> service.process(validMessage()));

            ProcessingOutcome firstOutcome = first.get(5, TimeUnit.SECONDS);
            ProcessingOutcome secondOutcome = second.get(5, TimeUnit.SECONDS);

            assertEquals(1, repository.confirmationUpdates.get());
            assertTrue(firstOutcome.duplicate() ^ secondOutcome.duplicate());
            assertEquals(OrderStatus.CONFIRMED, repository.order.get().status());
        } finally {
            executor.shutdownNow();
        }
    }

    private OrderProcessingService service(OrderRepository repository) {
        return new OrderProcessingService(repository, objectMapper);
    }

    private TestOrderRepository pendingRepository() {
        return new TestOrderRepository(order(OrderStatus.PENDING));
    }

    private OrderRecord order(OrderStatus status) {
        return new OrderRecord("order-1", "P001", 2, status, Instant.parse("2026-01-01T00:00:00Z"));
    }

    private String validMessage() {
        return "{\"orderId\":\"order-1\",\"productId\":\"P001\",\"quantity\":2}";
    }

    static class TestOrderRepository implements OrderRepository {
        final AtomicReference<OrderRecord> order;
        final AtomicInteger confirmationUpdates = new AtomicInteger();
        final AtomicInteger inventoryDeductions = new AtomicInteger();
        volatile boolean failReads;

        TestOrderRepository(OrderRecord initialOrder) {
            this.order = new AtomicReference<>(initialOrder);
        }

        @Override
        public Optional<OrderRecord> findById(String orderId) {
            if (failReads) {
                throw new WorkerInfrastructureException("Temporary DynamoDB failure", new RuntimeException());
            }
            return Optional.ofNullable(order.get());
        }

        @Override
        public synchronized ConfirmationResult confirmPendingOrder(String orderId, Instant updatedAt) {
            OrderRecord current = order.get();
            if (current.status() == OrderStatus.CONFIRMED) {
                return ConfirmationResult.ALREADY_CONFIRMED;
            }
            confirmationUpdates.incrementAndGet();
            order.set(new OrderRecord(current.orderId(), current.productId(), current.quantity(),
                    OrderStatus.CONFIRMED, updatedAt));
            return ConfirmationResult.CONFIRMED;
        }
    }

    private static final class BarrierOrderRepository extends TestOrderRepository {
        private final CountDownLatch reads = new CountDownLatch(2);

        BarrierOrderRepository(OrderRecord initialOrder) {
            super(initialOrder);
        }

        @Override
        public Optional<OrderRecord> findById(String orderId) {
            OrderRecord snapshot = order.get();
            reads.countDown();
            try {
                if (!reads.await(5, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Concurrent test did not reach read barrier");
                }
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(exception);
            }
            return Optional.ofNullable(snapshot);
        }
    }
}
