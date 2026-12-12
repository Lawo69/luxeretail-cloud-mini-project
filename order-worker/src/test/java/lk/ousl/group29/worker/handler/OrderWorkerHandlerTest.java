package lk.ousl.group29.worker.handler;

import com.amazonaws.services.lambda.runtime.events.SQSEvent;
import com.amazonaws.services.lambda.runtime.events.SQSBatchResponse;
import lk.ousl.group29.worker.config.WorkerConfiguration;
import lk.ousl.group29.worker.model.ConfirmationResult;
import lk.ousl.group29.worker.model.OrderRecord;
import lk.ousl.group29.worker.model.OrderStatus;
import lk.ousl.group29.worker.repository.OrderRepository;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OrderWorkerHandlerTest {

    @Test
    void mixedBatchReturnsOnlyFailedMessageIdentifiers() {
        OrderRepository repository = new OrderRepository() {
            @Override
            public Optional<OrderRecord> findById(String orderId) {
                if (!"order-1".equals(orderId)) {
                    return Optional.empty();
                }
                return Optional.of(new OrderRecord(
                        orderId, "P001", 2, OrderStatus.PENDING, Instant.parse("2026-01-01T00:00:00Z")));
            }

            @Override
            public ConfirmationResult confirmPendingOrder(String orderId, Instant updatedAt) {
                return ConfirmationResult.CONFIRMED;
            }
        };
        OrderWorkerHandler handler = new OrderWorkerHandler(repository, WorkerConfiguration.objectMapper());
        SQSEvent event = new SQSEvent();
        event.setRecords(List.of(
                message("message-success", "{\"orderId\":\"order-1\",\"productId\":\"P001\",\"quantity\":2}"),
                message("message-failure", "{not-json}")));

        SQSBatchResponse response = handler.handleRequest(event, null);

        assertEquals(1, response.getBatchItemFailures().size());
        assertEquals("message-failure", response.getBatchItemFailures().getFirst().getItemIdentifier());
    }

    private SQSEvent.SQSMessage message(String messageId, String body) {
        SQSEvent.SQSMessage message = new SQSEvent.SQSMessage();
        message.setMessageId(messageId);
        message.setBody(body);
        return message;
    }
}
