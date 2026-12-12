package lk.ousl.group29.worker.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.SQSEvent;
import com.amazonaws.services.lambda.runtime.events.SQSBatchResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lk.ousl.group29.worker.config.WorkerConfiguration;
import lk.ousl.group29.worker.repository.OrderRepository;
import lk.ousl.group29.worker.service.OrderProcessingService;
import lk.ousl.group29.worker.service.ProcessingOutcome;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class OrderWorkerHandler implements RequestHandler<SQSEvent, SQSBatchResponse> {

    private final ObjectMapper objectMapper;
    private final OrderProcessingService processingService;

    public OrderWorkerHandler() {
        this(WorkerConfiguration.orderRepository(), WorkerConfiguration.objectMapper());
    }

    public OrderWorkerHandler(OrderRepository orderRepository, ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.processingService = new OrderProcessingService(orderRepository, objectMapper);
    }

    @Override
    public SQSBatchResponse handleRequest(SQSEvent event, Context context) {
        List<SQSBatchResponse.BatchItemFailure> failures = new ArrayList<>();
        LambdaLogger logger = context == null ? null : context.getLogger();

        if (event == null || event.getRecords() == null) {
            return response(failures);
        }

        for (SQSEvent.SQSMessage record : event.getRecords()) {
            String messageId = record.getMessageId();
            try {
                ProcessingOutcome outcome = processingService.process(record.getBody());
                log(logger, outcome.orderId(), messageId,
                        outcome.duplicate() ? "DUPLICATE_CONFIRMED" : "CONFIRMED", true);
            } catch (RuntimeException exception) {
                failures.add(failure(messageId));
                log(logger, extractOrderId(record.getBody()), messageId,
                        exception.getClass().getSimpleName(), false);
            }
        }
        return response(failures);
    }

    private SQSBatchResponse response(List<SQSBatchResponse.BatchItemFailure> failures) {
        SQSBatchResponse response = new SQSBatchResponse();
        response.setBatchItemFailures(failures);
        return response;
    }

    private SQSBatchResponse.BatchItemFailure failure(String messageId) {
        SQSBatchResponse.BatchItemFailure failure = new SQSBatchResponse.BatchItemFailure();
        failure.setItemIdentifier(messageId);
        return failure;
    }

    private String extractOrderId(String body) {
        try {
            JsonNode node = objectMapper.readTree(body);
            JsonNode orderId = node.get("orderId");
            return orderId == null ? null : orderId.asText();
        } catch (Exception ignored) {
            return null;
        }
    }

    private void log(LambdaLogger logger, String orderId, String messageId, String processingStatus, boolean success) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("orderId", orderId);
        fields.put("messageId", messageId);
        fields.put("processingStatus", processingStatus);
        fields.put("success", success);
        try {
            String logLine = objectMapper.writeValueAsString(fields);
            if (logger == null) {
                System.out.println(logLine);
            } else {
                logger.log(logLine);
            }
        } catch (Exception exception) {
            if (logger != null) {
                logger.log("Worker log serialization failed for messageId=" + messageId);
            }
        }
    }
}
