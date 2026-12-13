package lk.ousl.group29.order.repository;

import lk.ousl.group29.order.model.Order;
import lk.ousl.group29.order.model.ProductSnapshot;

import java.util.List;
import java.util.Optional;

public interface OrderRepository {

    Optional<ProductSnapshot> findProduct(String productId);

    Order reserveStockAndCreateOrder(Order order);

    Optional<Order> findOrder(String orderId);

    void markDispatched(String orderId);

    List<Order> findPendingDispatchOrders();
}
