package lk.ousl.group29.customer.repository;

import java.time.Instant;
import java.util.Map;

import lk.ousl.group29.customer.exception.CustomerRepositoryException;
import lk.ousl.group29.customer.exception.DuplicateCustomerException;
import lk.ousl.group29.customer.model.Customer;
import lk.ousl.group29.customer.model.CustomerStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.CancellationReason;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemResponse;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanResponse;
import software.amazon.awssdk.services.dynamodb.model.TransactionCanceledException;
import software.amazon.awssdk.services.dynamodb.model.TransactWriteItemsRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DynamoDbCustomerRepositoryTest {

    private static final String TABLE_NAME = "customers-test";
    private static final Instant CREATED_AT =
            Instant.parse("2026-01-01T00:00:00Z");
    private static final Instant UPDATED_AT =
            Instant.parse("2026-01-02T00:00:00Z");

    private DynamoDbClient dynamoDbClient;
    private DynamoDbCustomerRepository repository;

    @BeforeEach
    void setUp() {
        dynamoDbClient = mock(DynamoDbClient.class);
        repository = new DynamoDbCustomerRepository(dynamoDbClient, TABLE_NAME);
    }

    @Test
    void shouldCreateCustomerAndReserveEmailInOneTransaction() {
        Customer customer = customer("C001", "john@example.com", CREATED_AT);

        assertEquals(customer, repository.create(customer));

        ArgumentCaptor<TransactWriteItemsRequest> request =
                ArgumentCaptor.forClass(TransactWriteItemsRequest.class);
        verify(dynamoDbClient).transactWriteItems(request.capture());

        assertEquals(2, request.getValue().transactItems().size());
        assertEquals(
                TABLE_NAME,
                request.getValue().transactItems().get(0).put().tableName()
        );
        assertEquals(
                "C001",
                request.getValue().transactItems().get(0)
                        .put().item().get("customerId").s()
        );
        assertEquals(
                "C001",
                request.getValue().transactItems().get(1)
                        .put().item().get("ownerCustomerId").s()
        );
    }

    @Test
    void shouldFindCustomerById() {
        Customer expected = customer("C001", "john@example.com", CREATED_AT);
        Map<String, AttributeValue> item = Map.of(
                "customerId", AttributeValue.fromS("C001"),
                "fullName", AttributeValue.fromS("John Silva"),
                "email", AttributeValue.fromS("john@example.com"),
                "phone", AttributeValue.fromS("0771234567"),
                "shippingAddress", AttributeValue.fromS("Colombo"),
                "status", AttributeValue.fromS("ACTIVE"),
                "createdAt", AttributeValue.fromS(CREATED_AT.toString()),
                "updatedAt", AttributeValue.fromS(CREATED_AT.toString())
        );
        when(dynamoDbClient.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder().item(item).build());

        assertEquals(expected, repository.findById("C001").orElseThrow());

        ArgumentCaptor<GetItemRequest> request =
                ArgumentCaptor.forClass(GetItemRequest.class);
        verify(dynamoDbClient).getItem(request.capture());
        assertEquals(TABLE_NAME, request.getValue().tableName());
        assertEquals("C001", request.getValue().key().get("customerId").s());
        assertTrue(request.getValue().consistentRead());
    }

    @Test
    void shouldReturnEmptyWhenCustomerDoesNotExist() {
        when(dynamoDbClient.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder().build());

        assertTrue(repository.findById("missing").isEmpty());
    }

    @Test
    void shouldUpdateCustomerWhenEmailIsUnchanged() {
        Customer expected = customer("C001", "john@example.com", CREATED_AT);
        Customer updated = customer("C001", "john@example.com", UPDATED_AT);

        assertTrue(repository.update(expected, updated));

        ArgumentCaptor<PutItemRequest> request =
                ArgumentCaptor.forClass(PutItemRequest.class);
        verify(dynamoDbClient).putItem(request.capture());

        assertEquals(TABLE_NAME, request.getValue().tableName());
        assertEquals(
                UPDATED_AT.toString(),
                request.getValue().item().get("updatedAt").s()
        );
        assertEquals(
                CREATED_AT.toString(),
                request.getValue().expressionAttributeValues()
                        .get(":expected").s()
        );
    }

    @Test
    void shouldRejectChangingCustomerId() {
        Customer expected = customer("C001", "john@example.com", CREATED_AT);
        Customer updated = customer("C002", "john@example.com", UPDATED_AT);

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.update(expected, updated)
        );
    }

    @Test
    void shouldWrapDynamoDbFailureWhenFindingCustomer() {
        when(dynamoDbClient.getItem(any(GetItemRequest.class)))
                .thenThrow(SdkClientException.builder()
                        .message("Database unavailable")
                        .build());

        CustomerRepositoryException exception = assertThrows(
                CustomerRepositoryException.class,
                () -> repository.findById("C001")
        );

        assertEquals("Customer database operation failed", exception.getMessage());
    }

    @Test
    void shouldReturnPageAndNextCursor() {
        when(dynamoDbClient.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder()
                        .lastEvaluatedKey(Map.of("customerId", AttributeValue.fromS("C002")))
                        .build());

        var page = repository.findPage(10, "C001");

        assertTrue(page.customers().isEmpty());
        assertEquals("C002", page.nextCursor());
        ArgumentCaptor<ScanRequest> request = ArgumentCaptor.forClass(ScanRequest.class);
        verify(dynamoDbClient).scan(request.capture());
        assertEquals("C001", request.getValue().exclusiveStartKey().get("customerId").s());
        assertEquals(10, request.getValue().limit());
    }

    @Test
    void shouldReturnNoCursorAtEndOfPage() {
        when(dynamoDbClient.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().build());

        var page = repository.findPage(10, null);

        assertTrue(page.customers().isEmpty());
        org.junit.jupiter.api.Assertions.assertNull(page.nextCursor());
    }

    @Test
    void shouldMapCustomersReturnedByScan() {
        Map<String, AttributeValue> item = Map.of(
                "customerId", AttributeValue.fromS("C001"),
                "fullName", AttributeValue.fromS("John Silva"),
                "email", AttributeValue.fromS("john@example.com"),
                "status", AttributeValue.fromS("ACTIVE"),
                "createdAt", AttributeValue.fromS(CREATED_AT.toString()),
                "updatedAt", AttributeValue.fromS(CREATED_AT.toString()));
        when(dynamoDbClient.scan(any(ScanRequest.class)))
                .thenReturn(ScanResponse.builder().items(item).build());

        var page = repository.findPage(10, " ");

        assertEquals(1, page.customers().size());
        assertEquals("C001", page.customers().get(0).customerId());
        org.junit.jupiter.api.Assertions.assertNull(page.customers().get(0).phone());
        org.junit.jupiter.api.Assertions.assertNull(page.customers().get(0).shippingAddress());
    }

    @Test
    void shouldReturnFalseWhenTransactionalUpdateIsStale() {
        when(dynamoDbClient.transactWriteItems(any(TransactWriteItemsRequest.class)))
                .thenThrow(TransactionCanceledException.builder()
                        .cancellationReasons(CancellationReason.builder()
                                .code("ConditionalCheckFailed").build())
                        .build());

        assertFalse(repository.update(
                customer("C001", "old@example.com", CREATED_AT),
                customer("C001", "new@example.com", UPDATED_AT)));
    }

    @Test
    void shouldChangeEmailUsingTransaction() {
        Customer expected = customer("C001", "old@example.com", CREATED_AT);
        Customer updated = customer("C001", "new@example.com", UPDATED_AT);

        assertTrue(repository.update(expected, updated));

        ArgumentCaptor<TransactWriteItemsRequest> request =
                ArgumentCaptor.forClass(TransactWriteItemsRequest.class);
        verify(dynamoDbClient).transactWriteItems(request.capture());
        assertEquals(3, request.getValue().transactItems().size());
        assertEquals("new@example.com", request.getValue().transactItems().get(0)
                .put().item().get("email").s());
        assertEquals("C001", request.getValue().transactItems().get(2)
                .delete().expressionAttributeValues().get(":owner").s());
    }

    @Test
    void shouldRejectDuplicateEmailOnCreate() {
        when(dynamoDbClient.transactWriteItems(any(TransactWriteItemsRequest.class)))
                .thenThrow(TransactionCanceledException.builder()
                        .cancellationReasons(
                                CancellationReason.builder().code("None").build(),
                                CancellationReason.builder().code("ConditionalCheckFailed").build())
                        .build());

        assertThrows(DuplicateCustomerException.class,
                () -> repository.create(customer("C001", "john@example.com", CREATED_AT)));
    }

    @Test
    void shouldReturnFalseWhenUpdateConditionFails() {
        when(dynamoDbClient.putItem(any(PutItemRequest.class)))
                .thenThrow(ConditionalCheckFailedException.builder().build());

        assertFalse(repository.update(
                customer("C001", "john@example.com", CREATED_AT),
                customer("C001", "john@example.com", UPDATED_AT)));
    }

    @Test
    void shouldRejectDuplicateEmailOnUpdate() {
        when(dynamoDbClient.transactWriteItems(any(TransactWriteItemsRequest.class)))
                .thenThrow(TransactionCanceledException.builder()
                        .cancellationReasons(
                                CancellationReason.builder().code("None").build(),
                                CancellationReason.builder().code("ConditionalCheckFailed").build())
                        .build());

        assertThrows(DuplicateCustomerException.class, () -> repository.update(
                customer("C001", "old@example.com", CREATED_AT),
                customer("C001", "new@example.com", UPDATED_AT)));
    }

    private Customer customer(String id, String email, Instant updatedAt) {
        return new Customer(
                id,
                "John Silva",
                email,
                "0771234567",
                "Colombo",
                CustomerStatus.ACTIVE,
                CREATED_AT,
                updatedAt
        );
    }
}
