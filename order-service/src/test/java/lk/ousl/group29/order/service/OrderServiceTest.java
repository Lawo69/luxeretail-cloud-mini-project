package lk.ousl.group29.order.service;

import lk.ousl.group29.order.dto.CreateOrderRequest;
import lk.ousl.group29.order.dto.OrderMessage;
import lk.ousl.group29.order.exception.InsufficientStockException;
import lk.ousl.group29.order.exception.OrderDispatchException;
import lk.ousl.group29.order.exception.OrderInfrastructureException;
import lk.ousl.group29.order.exception.OrderNotFoundException;
import lk.ousl.group29.order.messaging.OrderMessagePublisher;
import lk.ousl.group29.order.model.Order;
import lk.ousl.group29.order.model.ProductSnapshot;
import lk.ousl.group29.order.repository.InMemoryOrderRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderServiceTest {

    @Test
    void createsValidOrderAndPublishesMessage() {
        TestContext context = contextWithStock(10, new RecordingPublisher());

        Order order = context.service().createOrder(new CreateOrderRequest("TEST", 2));

        assertEquals("10.00", order.totalPrice().toPlainString());
        assertEquals(1, context.publisher().messages.size());
        assertEquals(order.orderId(), context.publisher().messages.getFirst().orderId());
    }

    @Test
    void retrievesExistingOrderAndRejectsMissingOrder() {
        TestContext context = contextWithStock(10, new RecordingPublisher());
        Order created = context.service().createOrder(new CreateOrderRequest("TEST", 1));

        assertEquals(created.orderId(), context.service().getOrder(created.orderId()).orderId());
        assertThrows(OrderNotFoundException.class, () -> context.service().getOrder("missing"));
    }

    @Test
    void rejectsInsufficientStockWithoutDeduction() {
        TestContext context = contextWithStock(2, new RecordingPublisher());

        assertThrows(InsufficientStockException.class,
                () -> context.service().createOrder(new CreateOrderRequest("TEST", 3)));
        assertEquals(2, context.repository().findProduct("TEST").orElseThrow().availableStock());
        assertTrue(context.publisher().messages.isEmpty());
    }

    @Test
    void deductsInventoryByAcceptedQuantity() {
        TestContext context = contextWithStock(10, new RecordingPublisher());

        context.service().createOrder(new CreateOrderRequest("TEST", 4));

        assertEquals(6, context.repository().findProduct("TEST").orElseThrow().availableStock());
    }

    @Test
    void concurrentAttemptsCannotOversell() throws Exception {
        int initialStock = 10;
        TestContext context = contextWithStock(initialStock, new RecordingPublisher());
        int attempts = 20;
        ExecutorService executor = Executors.newFixedThreadPool(attempts);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger accepted = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();

        for (int index = 0; index < attempts; index++) {
            executor.submit(() -> {
                try {
                    start.await();
                    context.service().createOrder(new CreateOrderRequest("TEST", 1));
                    accepted.incrementAndGet();
                } catch (InsufficientStockException exception) {
                    rejected.incrementAndGet();
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                }
            });
        }
        start.countDown();
        executor.shutdown();
        assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS));

        assertEquals(initialStock, accepted.get());
        assertEquals(attempts - initialStock, rejected.get());
        assertEquals(0, context.repository().findProduct("TEST").orElseThrow().availableStock());
        assertEquals(initialStock, context.publisher().messages.size());
    }

    @Test
    void failedPublicationLeavesRecoverablePendingOrder() {
        AlwaysFailingPublisher failingPublisher = new AlwaysFailingPublisher();
        InMemoryOrderRepository repository = repositoryWithStock(10);
        OrderDispatchService failedDispatch = new OrderDispatchService(repository, failingPublisher);
        OrderService service = new OrderService(repository, failedDispatch);

        OrderDispatchException exception = assertThrows(OrderDispatchException.class,
                () -> service.createOrder(new CreateOrderRequest("TEST", 2)));

        assertEquals(3, failingPublisher.attempts.get());
        assertEquals(8, repository.findProduct("TEST").orElseThrow().availableStock());
        assertEquals(1, repository.findPendingDispatchOrders().size());
        assertFalse(exception.getOrderId().isBlank());

        RecordingPublisher recoveredPublisher = new RecordingPublisher();
        DispatchRecoveryResult recoveryResult =
                new OrderDispatchService(repository, recoveredPublisher).recoverPendingDispatches();

        assertEquals(1, recoveredPublisher.messages.size());
        assertTrue(repository.findPendingDispatchOrders().isEmpty());
        assertEquals(new DispatchRecoveryResult(1, 1, 0), recoveryResult);
    }

    private TestContext contextWithStock(int stock, RecordingPublisher publisher) {
        InMemoryOrderRepository repository = repositoryWithStock(stock);
        OrderDispatchService dispatch = new OrderDispatchService(repository, publisher);
        return new TestContext(repository, publisher, new OrderService(repository, dispatch));
    }

    private InMemoryOrderRepository repositoryWithStock(int stock) {
        return new InMemoryOrderRepository(Map.of(
                "TEST", new ProductSnapshot("TEST", new BigDecimal("5.00"), stock)));
    }

    private record TestContext(
            InMemoryOrderRepository repository,
            RecordingPublisher publisher,
            OrderService service) {
    }

    private static class RecordingPublisher implements OrderMessagePublisher {
        private final List<OrderMessage> messages = new CopyOnWriteArrayList<>();

        @Override
        public void publish(OrderMessage message) {
            messages.add(message);
        }
    }

    private static class AlwaysFailingPublisher implements OrderMessagePublisher {
        private final AtomicInteger attempts = new AtomicInteger();

        @Override
        public void publish(OrderMessage message) {
            attempts.incrementAndGet();
            throw new OrderInfrastructureException("Queue unavailable");
        }
    }
}
