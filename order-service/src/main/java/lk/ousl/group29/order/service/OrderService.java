package lk.ousl.group29.order.service;

import lk.ousl.group29.order.dto.CreateOrderRequest;
import lk.ousl.group29.order.exception.InsufficientStockException;
import lk.ousl.group29.order.exception.OrderNotFoundException;
import lk.ousl.group29.order.exception.ProductNotFoundException;
import lk.ousl.group29.order.model.DispatchStatus;
import lk.ousl.group29.order.model.Order;
import lk.ousl.group29.order.model.OrderStatus;
import lk.ousl.group29.order.model.ProductSnapshot;
import lk.ousl.group29.order.repository.OrderRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderDispatchService dispatchService;

    public OrderService(OrderRepository orderRepository, OrderDispatchService dispatchService) {
        this.orderRepository = orderRepository;
        this.dispatchService = dispatchService;
    }

    public Order createOrder(CreateOrderRequest request) {
        ProductSnapshot product = orderRepository.findProduct(request.productId())
                .orElseThrow(() -> new ProductNotFoundException(request.productId()));
        if (product.availableStock() < request.quantity()) {
            throw new InsufficientStockException(request.productId());
        }

        Instant now = Instant.now();
        BigDecimal totalPrice = product.price().multiply(BigDecimal.valueOf(request.quantity()));
        Order order = new Order(
                UUID.randomUUID().toString(),
                product.productId(),
                request.quantity(),
                product.price(),
                totalPrice,
                OrderStatus.PENDING,
                now,
                now,
                DispatchStatus.PENDING);

        Order createdOrder = orderRepository.reserveStockAndCreateOrder(order);
        dispatchService.dispatch(createdOrder);
        return orderRepository.findOrder(createdOrder.orderId()).orElse(createdOrder);
    }

    public Order getOrder(String orderId) {
        return orderRepository.findOrder(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));
    }
}
