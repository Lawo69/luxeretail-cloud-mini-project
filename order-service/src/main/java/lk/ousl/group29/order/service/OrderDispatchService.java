package lk.ousl.group29.order.service;

import lk.ousl.group29.order.dto.OrderMessage;
import lk.ousl.group29.order.exception.OrderDispatchException;
import lk.ousl.group29.order.messaging.OrderMessagePublisher;
import lk.ousl.group29.order.model.Order;
import lk.ousl.group29.order.repository.OrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class OrderDispatchService {

    private static final Logger LOGGER = LoggerFactory.getLogger(OrderDispatchService.class);
    private static final int MAX_ATTEMPTS = 3;

    private final OrderRepository orderRepository;
    private final OrderMessagePublisher messagePublisher;

    public OrderDispatchService(OrderRepository orderRepository, OrderMessagePublisher messagePublisher) {
        this.orderRepository = orderRepository;
        this.messagePublisher = messagePublisher;
    }

    public void dispatch(Order order) {
        RuntimeException lastFailure = null;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                messagePublisher.publish(toMessage(order));
                orderRepository.markDispatched(order.orderId());
                return;
            } catch (RuntimeException exception) {
                lastFailure = exception;
                LOGGER.warn("Order message dispatch attempt {} failed for order {}", attempt, order.orderId());
            }
        }
        throw new OrderDispatchException(order.orderId(), lastFailure);
    }

    public DispatchRecoveryResult recoverPendingDispatches() {
        int attempted = 0;
        int dispatched = 0;
        int failed = 0;
        for (Order order : orderRepository.findPendingDispatchOrders()) {
            attempted++;
            try {
                dispatch(order);
                dispatched++;
            } catch (OrderDispatchException exception) {
                failed++;
                LOGGER.error("Order message remains pending for order {}", order.orderId());
            }
        }
        return new DispatchRecoveryResult(attempted, dispatched, failed);
    }

    private OrderMessage toMessage(Order order) {
        return new OrderMessage(order.orderId(), order.productId(), order.quantity());
    }
}
