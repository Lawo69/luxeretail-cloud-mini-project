package lk.ousl.group29.worker.repository;

import lk.ousl.group29.worker.exception.OrderNotFoundException;
import lk.ousl.group29.worker.exception.UnexpectedOrderStateException;
import lk.ousl.group29.worker.exception.WorkerInfrastructureException;
import lk.ousl.group29.worker.model.ConfirmationResult;
import lk.ousl.group29.worker.model.OrderRecord;
import lk.ousl.group29.worker.model.OrderStatus;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;
import software.amazon.awssdk.services.dynamodb.model.DynamoDbException;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.UpdateItemRequest;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

public class DynamoDbOrderRepository implements OrderRepository {

    private static final String ORDER_ID = "orderId";
    private static final String STATUS = "status";
    private static final String UPDATED_AT = "updatedAt";

    private final DynamoDbClient client;
    private final String ordersTable;

    public DynamoDbOrderRepository(DynamoDbClient client, String ordersTable) {
        this.client = client;
        this.ordersTable = ordersTable;
    }

    @Override
    public Optional<OrderRecord> findById(String orderId) {
        try {
            Map<String, AttributeValue> item = client.getItem(GetItemRequest.builder()
                    .tableName(ordersTable)
                    .consistentRead(true)
                    .key(Map.of(ORDER_ID, AttributeValue.fromS(orderId)))
                    .build()).item();
            return item == null || item.isEmpty() ? Optional.empty() : Optional.of(toOrder(item));
        } catch (DynamoDbException exception) {
            throw infrastructureFailure(exception);
        }
    }

    @Override
    public ConfirmationResult confirmPendingOrder(String orderId, Instant updatedAt) {
        try {
            client.updateItem(UpdateItemRequest.builder()
                    .tableName(ordersTable)
                    .key(Map.of(ORDER_ID, AttributeValue.fromS(orderId)))
                    .updateExpression("SET #status = :confirmed, #updatedAt = :updatedAt")
                    .conditionExpression("attribute_exists(#orderId) AND #status = :pending")
                    .expressionAttributeNames(Map.of(
                            "#orderId", ORDER_ID,
                            "#status", STATUS,
                            "#updatedAt", UPDATED_AT))
                    .expressionAttributeValues(Map.of(
                            ":pending", AttributeValue.fromS(OrderStatus.PENDING.name()),
                            ":confirmed", AttributeValue.fromS(OrderStatus.CONFIRMED.name()),
                            ":updatedAt", AttributeValue.fromS(updatedAt.toString())))
                    .build());
            return ConfirmationResult.CONFIRMED;
        } catch (ConditionalCheckFailedException exception) {
            OrderRecord latest = findById(orderId).orElseThrow(() -> new OrderNotFoundException(orderId));
            if (latest.status() == OrderStatus.CONFIRMED) {
                return ConfirmationResult.ALREADY_CONFIRMED;
            }
            if (latest.status() == OrderStatus.FAILED) {
                throw new UnexpectedOrderStateException(orderId, latest.status().name());
            }
            throw new WorkerInfrastructureException("Conditional order confirmation could not be resolved", exception);
        } catch (DynamoDbException exception) {
            throw infrastructureFailure(exception);
        }
    }

    private OrderRecord toOrder(Map<String, AttributeValue> item) {
        return new OrderRecord(
                item.get(ORDER_ID).s(),
                item.get("productId").s(),
                Integer.valueOf(item.get("quantity").n()),
                OrderStatus.valueOf(item.get(STATUS).s()),
                Instant.parse(item.get(UPDATED_AT).s()));
    }

    private WorkerInfrastructureException infrastructureFailure(DynamoDbException cause) {
        return new WorkerInfrastructureException("Order data is temporarily unavailable", cause);
    }
}
