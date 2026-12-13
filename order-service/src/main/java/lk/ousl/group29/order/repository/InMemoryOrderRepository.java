package lk.ousl.group29.order.repository;

import lk.ousl.group29.order.exception.InsufficientStockException;
import lk.ousl.group29.order.exception.OrderInfrastructureException;
import lk.ousl.group29.order.model.DispatchStatus;
import lk.ousl.group29.order.model.Order;
import lk.ousl.group29.order.model.ProductSnapshot;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Repository
@Profile("local")
public class InMemoryOrderRepository implements OrderRepository {

    private final ConcurrentMap<String, ProductSnapshot> inventory = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, Order> orders = new ConcurrentHashMap<>();
    private final Object transactionLock = new Object();

    public InMemoryOrderRepository() {
        seed("P001", "49.99", 100);
        seed("P002", "89.99", 50);
        seed("P003", "39.99", 75);
        seed("P004", "24.99", 80);
        seed("P005", "29.99", 60);
    }

    public InMemoryOrderRepository(Map<String, ProductSnapshot> initialInventory) {
        inventory.putAll(initialInventory);
    }

    @Override
    public Optional<ProductSnapshot> findProduct(String productId) {
        return Optional.ofNullable(inventory.get(productId));
    }

    @Override
    public Order reserveStockAndCreateOrder(Order order) {
        synchronized (transactionLock) {
            ProductSnapshot current = inventory.get(order.productId());
            if (current == null) {
                throw new OrderInfrastructureException("Product changed during order creation");
            }
            if (current.price().compareTo(order.unitPrice()) != 0) {
                throw new OrderInfrastructureException("Product price changed during order creation");
            }
            if (current.availableStock() < order.quantity()) {
                throw new InsufficientStockException(order.productId());
            }
            if (orders.containsKey(order.orderId())) {
                throw new OrderInfrastructureException("Generated order ID already exists");
            }
            inventory.put(order.productId(), new ProductSnapshot(
                    current.productId(), current.price(), current.availableStock() - order.quantity()));
            orders.put(order.orderId(), order);
            return order;
        }
    }

    @Override
    public Optional<Order> findOrder(String orderId) {
        return Optional.ofNullable(orders.get(orderId));
    }

    @Override
    public void markDispatched(String orderId) {
        orders.computeIfPresent(orderId, (id, order) -> order.withDispatchStatus(DispatchStatus.DISPATCHED));
    }

    @Override
    public List<Order> findPendingDispatchOrders() {
        return orders.values().stream()
                .filter(order -> order.dispatchStatus() == DispatchStatus.PENDING)
                .toList();
    }

    private void seed(String productId, String price, int stock) {
        inventory.put(productId, new ProductSnapshot(productId, new BigDecimal(price), stock));
    }
}
