package lk.ousl.group29.order.repository;

import lk.ousl.group29.order.exception.InsufficientStockException;
import lk.ousl.group29.order.exception.OrderInfrastructureException;
import lk.ousl.group29.order.model.DispatchStatus;
import lk.ousl.group29.order.model.Order;
import lk.ousl.group29.order.model.OrderStatus;
import lk.ousl.group29.order.model.ProductSnapshot;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.DynamoDbException;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.Put;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;
import software.amazon.awssdk.services.dynamodb.model.TransactionCanceledException;
import software.amazon.awssdk.services.dynamodb.model.TransactWriteItem;
import software.amazon.awssdk.services.dynamodb.model.TransactWriteItemsRequest;
import software.amazon.awssdk.services.dynamodb.model.Update;
import software.amazon.awssdk.services.dynamodb.model.UpdateItemRequest;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
@Profile("aws")
public class DynamoDbOrderRepository implements OrderRepository {

    private static final String PRODUCT_ID = "productId";
    private static final String AVAILABLE_STOCK = "availableStock";
    private static final String PRICE = "price";
    private static final String ORDER_ID = "orderId";
    private static final String DISPATCH_STATUS = "dispatchStatus";

    private final DynamoDbClient client;
    private final String inventoryTable;
    private final String ordersTable;

    public DynamoDbOrderRepository(
            DynamoDbClient client,
            @Value("${order.aws.inventory-table:g29-luxeretail-inventory}") String inventoryTable,
            @Value("${order.aws.orders-table:g29-luxeretail-orders}") String ordersTable) {
        this.client = client;
        this.inventoryTable = inventoryTable;
        this.ordersTable = ordersTable;
    }

    @Override
    public Optional<ProductSnapshot> findProduct(String productId) {
        try {
            Map<String, AttributeValue> item = client.getItem(GetItemRequest.builder()
                    .tableName(inventoryTable)
                    .consistentRead(true)
                    .key(Map.of(PRODUCT_ID, AttributeValue.fromS(productId)))
                    .build()).item();
            if (item == null || item.isEmpty()) {
                return Optional.empty();
            }
            return Optional.of(new ProductSnapshot(productId,
                    new BigDecimal(item.get(PRICE).n()),
                    Integer.parseInt(item.get(AVAILABLE_STOCK).n())));
        } catch (DynamoDbException exception) {
            throw infrastructureFailure(exception);
        }
    }

    @Override
    public Order reserveStockAndCreateOrder(Order order) {
        Update inventoryUpdate = Update.builder()
                .tableName(inventoryTable)
                .key(Map.of(PRODUCT_ID, AttributeValue.fromS(order.productId())))
                .updateExpression("SET #stock = #stock - :quantity")
                .conditionExpression("attribute_exists(#productId) AND #stock >= :quantity AND #price = :price")
                .expressionAttributeNames(Map.of(
                        "#productId", PRODUCT_ID,
                        "#stock", AVAILABLE_STOCK,
                        "#price", PRICE))
                .expressionAttributeValues(Map.of(
                        ":quantity", AttributeValue.fromN(order.quantity().toString()),
                        ":price", AttributeValue.fromN(order.unitPrice().toPlainString())))
                .build();

        Put orderPut = Put.builder()
                .tableName(ordersTable)
                .item(toItem(order))
                .conditionExpression("attribute_not_exists(#orderId)")
                .expressionAttributeNames(Map.of("#orderId", ORDER_ID))
                .build();

        try {
            client.transactWriteItems(TransactWriteItemsRequest.builder()
                    .transactItems(
                            TransactWriteItem.builder().update(inventoryUpdate).build(),
                            TransactWriteItem.builder().put(orderPut).build())
                    .build());
            return order;
        } catch (TransactionCanceledException exception) {
            ProductSnapshot current = findProduct(order.productId()).orElse(null);
            if (current != null && current.availableStock() < order.quantity()) {
                throw new InsufficientStockException(order.productId());
            }
            throw new OrderInfrastructureException("Order transaction could not be completed", exception);
        } catch (DynamoDbException exception) {
            throw infrastructureFailure(exception);
        }
    }

    @Override
    public Optional<Order> findOrder(String orderId) {
        try {
            Map<String, AttributeValue> item = client.getItem(GetItemRequest.builder()
                    .tableName(ordersTable)
                    .key(Map.of(ORDER_ID, AttributeValue.fromS(orderId)))
                    .build()).item();
            return item == null || item.isEmpty() ? Optional.empty() : Optional.of(toOrder(item));
        } catch (DynamoDbException exception) {
            throw infrastructureFailure(exception);
        }
    }

    @Override
    public void markDispatched(String orderId) {
        try {
            client.updateItem(UpdateItemRequest.builder()
                    .tableName(ordersTable)
                    .key(Map.of(ORDER_ID, AttributeValue.fromS(orderId)))
                    .updateExpression("SET #dispatch = :dispatched, #updatedAt = :updatedAt")
                    .expressionAttributeNames(Map.of(
                            "#dispatch", DISPATCH_STATUS,
                            "#updatedAt", "updatedAt"))
                    .expressionAttributeValues(Map.of(
                            ":dispatched", AttributeValue.fromS(DispatchStatus.DISPATCHED.name()),
                            ":updatedAt", AttributeValue.fromS(Instant.now().toString())))
                    .build());
        } catch (DynamoDbException exception) {
            throw infrastructureFailure(exception);
        }
    }

    @Override
    public List<Order> findPendingDispatchOrders() {
        try {
            List<Order> orders = new ArrayList<>();
            ScanRequest request = ScanRequest.builder()
                    .tableName(ordersTable)
                    .filterExpression("#dispatch = :pending")
                    .expressionAttributeNames(Map.of("#dispatch", DISPATCH_STATUS))
                    .expressionAttributeValues(Map.of(":pending", AttributeValue.fromS(DispatchStatus.PENDING.name())))
                    .build();
            client.scanPaginator(request).items().stream().map(this::toOrder).forEach(orders::add);
            return List.copyOf(orders);
        } catch (DynamoDbException exception) {
            throw infrastructureFailure(exception);
        }
    }

    private Map<String, AttributeValue> toItem(Order order) {
        return Map.of(
                ORDER_ID, AttributeValue.fromS(order.orderId()),
                PRODUCT_ID, AttributeValue.fromS(order.productId()),
                "quantity", AttributeValue.fromN(order.quantity().toString()),
                "unitPrice", AttributeValue.fromN(order.unitPrice().toPlainString()),
                "totalPrice", AttributeValue.fromN(order.totalPrice().toPlainString()),
                "status", AttributeValue.fromS(order.status().name()),
                "createdAt", AttributeValue.fromS(order.createdAt().toString()),
                "updatedAt", AttributeValue.fromS(order.updatedAt().toString()),
                DISPATCH_STATUS, AttributeValue.fromS(order.dispatchStatus().name()));
    }

    private Order toOrder(Map<String, AttributeValue> item) {
        return new Order(
                item.get(ORDER_ID).s(),
                item.get(PRODUCT_ID).s(),
                Integer.valueOf(item.get("quantity").n()),
                new BigDecimal(item.get("unitPrice").n()),
                new BigDecimal(item.get("totalPrice").n()),
                OrderStatus.valueOf(item.get("status").s()),
                Instant.parse(item.get("createdAt").s()),
                Instant.parse(item.get("updatedAt").s()),
                DispatchStatus.valueOf(item.get(DISPATCH_STATUS).s()));
    }

    private OrderInfrastructureException infrastructureFailure(DynamoDbException cause) {
        return new OrderInfrastructureException("Order data is temporarily unavailable", cause);
    }
}
