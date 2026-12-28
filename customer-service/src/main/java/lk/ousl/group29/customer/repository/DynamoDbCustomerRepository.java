package lk.ousl.group29.customer.repository;

import lk.ousl.group29.customer.exception.CustomerRepositoryException;
import lk.ousl.group29.customer.exception.DuplicateCustomerException;
import lk.ousl.group29.customer.model.Customer;
import lk.ousl.group29.customer.model.CustomerStatus;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Repository
@Profile("aws")
public class DynamoDbCustomerRepository
        implements CustomerRepository {

    private final DynamoDbClient dynamoDbClient;
    private final String tableName;

    public DynamoDbCustomerRepository(
            DynamoDbClient dynamoDbClient,
            @Value("${customer.aws.table-name}")
            String tableName) {

        this.dynamoDbClient = dynamoDbClient;
        this.tableName = tableName;
    }

    @Override
    public Customer create(Customer customer) {

        Put customerPut = Put.builder()
                .tableName(tableName)
                .item(toItem(customer))
                .conditionExpression("attribute_not_exists(#id)")
                .expressionAttributeNames(
                        Map.of("#id", "customerId"))
                .build();

        try {
            dynamoDbClient.transactWriteItems(
                    TransactWriteItemsRequest.builder()
                            .transactItems(
                                    TransactWriteItem.builder()
                                            .put(customerPut).build(),
                                    emailReservation(customer)
                            )
                            .build()
            );

            return customer;

        } catch (TransactionCanceledException exception) {

            if (conditionalFailure(exception, 1)) {
                throw new DuplicateCustomerException();
            }

            throw repositoryFailure(exception);

        } catch (SdkException exception) {
            throw repositoryFailure(exception);
        }
    }

    @Override
    public Optional<Customer> findById(String customerId) {

        try {
            Map<String, AttributeValue> item =
                    dynamoDbClient.getItem(
                            GetItemRequest.builder()
                                    .tableName(tableName)
                                    .key(key(customerId))
                                    .consistentRead(true)
                                    .build()
                    ).item();

            if (item.isEmpty()
                    || !item.containsKey("fullName")) {
                return Optional.empty();
            }

            return Optional.of(toCustomer(item));

        } catch (SdkException exception) {
            throw repositoryFailure(exception);
        }
    }

    @Override
    public CustomerPage findPage(int limit, String cursor) {

        try {
            ScanRequest.Builder request = ScanRequest.builder()
                    .tableName(tableName)
                    .limit(limit)
                    .filterExpression("attribute_exists(#name)")
                    .expressionAttributeNames(
                            Map.of("#name", "fullName"));

            if (cursor != null && !cursor.isBlank()) {
                request.exclusiveStartKey(key(cursor));
            }

            ScanResponse result =
                    dynamoDbClient.scan(request.build());

            String nextCursor =
                    result.lastEvaluatedKey().isEmpty()
                            ? null
                            : result.lastEvaluatedKey()
                                    .get("customerId").s();

            return new CustomerPage(
                    result.items().stream()
                            .map(this::toCustomer)
                            .toList(),
                    nextCursor
            );

        } catch (SdkException exception) {
            throw repositoryFailure(exception);
        }
    }

    @Override
    public boolean update(Customer expected, Customer updated) {

        if (!expected.customerId().equals(updated.customerId())) {
            throw new IllegalArgumentException(
                    "Customer ID cannot be changed");
        }

        Put customerPut = Put.builder()
                .tableName(tableName)
                .item(toItem(updated))
                .conditionExpression(
                        "attribute_exists(#id) AND #updated = :expected")
                .expressionAttributeNames(Map.of(
                        "#id", "customerId",
                        "#updated", "updatedAt"
                ))
                .expressionAttributeValues(Map.of(
                        ":expected", AttributeValue.fromS(
                                expected.updatedAt().toString())
                ))
                .build();

        boolean emailChanged = !emailKey(expected.email())
                .equals(emailKey(updated.email()));

        try {
            if (emailChanged) {

                Delete oldReservation = Delete.builder()
                        .tableName(tableName)
                        .key(key(emailKey(expected.email())))
                        .conditionExpression("#owner = :owner")
                        .expressionAttributeNames(
                                Map.of("#owner", "ownerCustomerId"))
                        .expressionAttributeValues(Map.of(
                                ":owner", AttributeValue.fromS(
                                        expected.customerId())
                        ))
                        .build();

                dynamoDbClient.transactWriteItems(
                        TransactWriteItemsRequest.builder()
                                .transactItems(
                                        TransactWriteItem.builder()
                                                .put(customerPut).build(),
                                        emailReservation(updated),
                                        TransactWriteItem.builder()
                                                .delete(oldReservation).build()
                                )
                                .build()
                );

            } else {

                dynamoDbClient.putItem(
                        PutItemRequest.builder()
                                .tableName(tableName)
                                .item(customerPut.item())
                                .conditionExpression(
                                        customerPut.conditionExpression())
                                .expressionAttributeNames(
                                        customerPut.expressionAttributeNames())
                                .expressionAttributeValues(
                                        customerPut.expressionAttributeValues())
                                .build()
                );
            }

            return true;

        } catch (ConditionalCheckFailedException exception) {
            return false;

        } catch (TransactionCanceledException exception) {

            if (conditionalFailure(exception, 0)) {
                return false;
            }

            if (conditionalFailure(exception, 1)) {
                throw new DuplicateCustomerException();
            }

            throw repositoryFailure(exception);

        } catch (SdkException exception) {
            throw repositoryFailure(exception);
        }
    }

    private TransactWriteItem emailReservation(Customer customer) {

        Put reservation = Put.builder()
                .tableName(tableName)
                .item(Map.of(
                        "customerId",
                        AttributeValue.fromS(emailKey(customer.email())),
                        "ownerCustomerId",
                        AttributeValue.fromS(customer.customerId())
                ))
                .conditionExpression("attribute_not_exists(#id)")
                .expressionAttributeNames(
                        Map.of("#id", "customerId"))
                .build();

        return TransactWriteItem.builder()
                .put(reservation)
                .build();
    }

    private String emailKey(String email) {

        String normalized = email.trim()
                .toLowerCase(Locale.ROOT);

        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(normalized.getBytes(StandardCharsets.UTF_8));

            return "EMAIL#" + HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(
                    "SHA-256 unavailable", exception);
        }
    }

    private boolean conditionalFailure(
            TransactionCanceledException exception,
            int index) {

        return exception.cancellationReasons().size() > index
                && "ConditionalCheckFailed".equals(
                        exception.cancellationReasons()
                                .get(index).code());
    }

    private Map<String, AttributeValue> key(String customerId) {

        return Map.of(
                "customerId", AttributeValue.fromS(customerId)
        );
    }

    private Map<String, AttributeValue> toItem(Customer customer) {

        Map<String, AttributeValue> item = new HashMap<>();

        item.put("customerId",
                AttributeValue.fromS(customer.customerId()));

        item.put("fullName",
                AttributeValue.fromS(customer.fullName()));

        item.put("email",
                AttributeValue.fromS(customer.email()));

        if (customer.phone() != null) {
            item.put("phone",
                    AttributeValue.fromS(customer.phone()));
        }

        if (customer.shippingAddress() != null) {
            item.put("shippingAddress",
                    AttributeValue.fromS(customer.shippingAddress()));
        }

        item.put("status",
                AttributeValue.fromS(customer.status().name()));

        item.put("createdAt",
                AttributeValue.fromS(customer.createdAt().toString()));

        item.put("updatedAt",
                AttributeValue.fromS(customer.updatedAt().toString()));

        return item;
    }

    private Customer toCustomer(
            Map<String, AttributeValue> item) {

        return new Customer(
                item.get("customerId").s(),
                item.get("fullName").s(),
                item.get("email").s(),
                item.containsKey("phone")
                        ? item.get("phone").s() : null,
                item.containsKey("shippingAddress")
                        ? item.get("shippingAddress").s() : null,
                CustomerStatus.valueOf(item.get("status").s()),
                Instant.parse(item.get("createdAt").s()),
                Instant.parse(item.get("updatedAt").s())
        );
    }

    private CustomerRepositoryException repositoryFailure(
            Throwable cause) {

        return new CustomerRepositoryException(
                "Customer database operation failed", cause);
    }
}
