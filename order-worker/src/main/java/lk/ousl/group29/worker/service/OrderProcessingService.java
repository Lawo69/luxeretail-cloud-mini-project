package lk.ousl.group29.worker.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lk.ousl.group29.worker.exception.InvalidOrderMessageException;
import lk.ousl.group29.worker.exception.OrderNotFoundException;
import lk.ousl.group29.worker.exception.UnexpectedOrderStateException;
import lk.ousl.group29.worker.model.ConfirmationResult;
import lk.ousl.group29.worker.model.OrderMessage;
import lk.ousl.group29.worker.model.OrderRecord;
import lk.ousl.group29.worker.model.OrderStatus;
import lk.ousl.group29.worker.repository.OrderRepository;

import java.time.Instant;

public class OrderProcessingService {

    private final OrderRepository orderRepository;
    private final ObjectMapper objectMapper;

    public OrderProcessingService(OrderRepository orderRepository, ObjectMapper objectMapper) {
        this.orderRepository = orderRepository;
        this.objectMapper = objectMapper;
    }

    public ProcessingOutcome process(String messageBody) {
        OrderMessage message = parseAndValidate(messageBody);
        OrderRecord order = orderRepository.findById(message.orderId())
                .orElseThrow(() -> new OrderNotFoundException(message.orderId()));

        if (order.status() == OrderStatus.CONFIRMED) {
            return new ProcessingOutcome(order.orderId(), true);
        }
        if (order.status() != OrderStatus.PENDING) {
            throw new UnexpectedOrderStateException(order.orderId(), order.status().name());
        }

        ConfirmationResult result = orderRepository.confirmPendingOrder(order.orderId(), Instant.now());
        return new ProcessingOutcome(order.orderId(), result == ConfirmationResult.ALREADY_CONFIRMED);
    }

    private OrderMessage parseAndValidate(String messageBody) {
        final OrderMessage message;
        try {
            message = objectMapper.readValue(messageBody, OrderMessage.class);
        } catch (JsonProcessingException | IllegalArgumentException exception) {
            throw new InvalidOrderMessageException("Malformed order message", exception);
        }
        if (message.orderId() == null || message.orderId().isBlank()) {
            throw new InvalidOrderMessageException("orderId is required");
        }
        if (message.productId() == null || message.productId().isBlank()) {
            throw new InvalidOrderMessageException("productId is required");
        }
        if (message.quantity() == null || message.quantity() <= 0) {
            throw new InvalidOrderMessageException("quantity must be greater than zero");
        }
        return message;
    }
}
