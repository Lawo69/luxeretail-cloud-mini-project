package lk.ousl.group29.inventory.repository;

import lk.ousl.group29.inventory.exception.DuplicateProductException;
import lk.ousl.group29.inventory.exception.ProductRepositoryException;
import lk.ousl.group29.inventory.model.Product;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;
import software.amazon.awssdk.services.dynamodb.model.DynamoDbException;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
@Profile("aws")
public class DynamoDbProductRepository implements ProductRepository {

    private static final String PRODUCT_ID = "productId";
    private static final String PRODUCT_NAME = "productName";
    private static final String PRICE = "price";
    private static final String AVAILABLE_STOCK = "availableStock";

    private final DynamoDbClient dynamoDbClient;
    private final String tableName;

    public DynamoDbProductRepository(
            DynamoDbClient dynamoDbClient,
            @Value("${inventory.aws.table-name:g29-luxeretail-inventory}") String tableName) {
        this.dynamoDbClient = dynamoDbClient;
        this.tableName = tableName;
    }

    @Override
    public List<Product> findAll() {
        try {
            List<Product> products = new ArrayList<>();
            ScanRequest request = ScanRequest.builder().tableName(tableName).build();
            dynamoDbClient.scanPaginator(request).items().stream()
                    .map(this::toProduct)
                    .forEach(products::add);
            return List.copyOf(products);
        } catch (DynamoDbException exception) {
            throw repositoryFailure(exception);
        }
    }

    @Override
    public Optional<Product> findById(String productId) {
        try {
            GetItemRequest request = GetItemRequest.builder()
                    .tableName(tableName)
                    .key(Map.of(PRODUCT_ID, AttributeValue.fromS(productId)))
                    .build();
            Map<String, AttributeValue> item = dynamoDbClient.getItem(request).item();
            return item == null || item.isEmpty() ? Optional.empty() : Optional.of(toProduct(item));
        } catch (DynamoDbException exception) {
            throw repositoryFailure(exception);
        }
    }

    @Override
    public Product create(Product product) {
        PutItemRequest request = PutItemRequest.builder()
                .tableName(tableName)
                .item(toItem(product))
                .conditionExpression("attribute_not_exists(#productId)")
                .expressionAttributeNames(Map.of("#productId", PRODUCT_ID))
                .build();
        try {
            dynamoDbClient.putItem(request);
            return product;
        } catch (ConditionalCheckFailedException exception) {
            throw new DuplicateProductException(product.productId());
        } catch (DynamoDbException exception) {
            throw repositoryFailure(exception);
        }
    }

    private Map<String, AttributeValue> toItem(Product product) {
        return Map.of(
                PRODUCT_ID, AttributeValue.fromS(product.productId()),
                PRODUCT_NAME, AttributeValue.fromS(product.productName()),
                PRICE, AttributeValue.fromN(product.price().toPlainString()),
                AVAILABLE_STOCK, AttributeValue.fromN(product.availableStock().toString()));
    }

    private Product toProduct(Map<String, AttributeValue> item) {
        return new Product(
                item.get(PRODUCT_ID).s(),
                item.get(PRODUCT_NAME).s(),
                new BigDecimal(item.get(PRICE).n()),
                Integer.valueOf(item.get(AVAILABLE_STOCK).n()));
    }

    private ProductRepositoryException repositoryFailure(DynamoDbException cause) {
        return new ProductRepositoryException("Inventory data is temporarily unavailable", cause);
    }
}
