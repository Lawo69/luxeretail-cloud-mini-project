package lk.ousl.group29.worker.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lk.ousl.group29.worker.repository.DynamoDbOrderRepository;
import lk.ousl.group29.worker.repository.OrderRepository;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

public final class WorkerConfiguration {

    private static final String DEFAULT_REGION = "ap-southeast-1";
    private static final String DEFAULT_ORDERS_TABLE = "g29-luxeretail-orders";

    private WorkerConfiguration() {
    }

    public static ObjectMapper objectMapper() {
        return new ObjectMapper().registerModule(new JavaTimeModule());
    }

    public static OrderRepository orderRepository() {
        String region = environment("AWS_REGION", DEFAULT_REGION);
        String ordersTable = environment("ORDERS_TABLE_NAME", DEFAULT_ORDERS_TABLE);
        DynamoDbClient client = DynamoDbClient.builder()
                .region(Region.of(region))
                .credentialsProvider(DefaultCredentialsProvider.builder().build())
                .build();
        return new DynamoDbOrderRepository(client, ordersTable);
    }

    private static String environment(String name, String defaultValue) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? defaultValue : value;
    }
}
