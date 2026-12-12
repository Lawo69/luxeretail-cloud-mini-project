package lk.ousl.group29.order.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lk.ousl.group29.order.dto.OrderMessage;
import lk.ousl.group29.order.exception.OrderInfrastructureException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.SqsException;

@Component
@Profile("aws")
public class SqsOrderMessagePublisher implements OrderMessagePublisher {

    private final SqsClient sqsClient;
    private final ObjectMapper objectMapper;
    private final String queueUrl;

    public SqsOrderMessagePublisher(
            SqsClient sqsClient,
            ObjectMapper objectMapper,
            @Value("${order.aws.queue-url}") String queueUrl) {
        this.sqsClient = sqsClient;
        this.objectMapper = objectMapper;
        this.queueUrl = queueUrl;
    }

    @Override
    public void publish(OrderMessage message) {
        String messageBody;
        try {
            messageBody = objectMapper.writeValueAsString(message);
        } catch (JsonProcessingException exception) {
            throw new OrderInfrastructureException("Order message could not be published", exception);
        }
        try {
            sqsClient.sendMessage(request -> request.queueUrl(queueUrl).messageBody(messageBody));
        } catch (SqsException exception) {
            throw new OrderInfrastructureException("Order message could not be published", exception);
        }
    }
}
