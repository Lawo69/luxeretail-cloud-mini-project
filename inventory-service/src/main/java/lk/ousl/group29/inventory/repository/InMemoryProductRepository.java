package lk.ousl.group29.inventory.repository;

import lk.ousl.group29.inventory.exception.DuplicateProductException;
import lk.ousl.group29.inventory.model.Product;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Repository
@Profile("local")
public class InMemoryProductRepository implements ProductRepository {

    private final ConcurrentMap<String, Product> products = new ConcurrentHashMap<>();

    public InMemoryProductRepository() {
        seed("P001", "Wireless Headphones", "49.99", 100);
        seed("P002", "Smart Watch", "89.99", 50);
        seed("P003", "Wireless Speaker", "39.99", 75);
        seed("P004", "Laptop Stand", "24.99", 80);
        seed("P005", "USB-C Hub", "29.99", 60);
    }

    @Override
    public List<Product> findAll() {
        return products.values().stream()
                .sorted(Comparator.comparing(Product::productId))
                .toList();
    }

    @Override
    public Optional<Product> findById(String productId) {
        return Optional.ofNullable(products.get(productId));
    }

    @Override
    public Product create(Product product) {
        if (products.putIfAbsent(product.productId(), product) != null) {
            throw new DuplicateProductException(product.productId());
        }
        return product;
    }

    private void seed(String id, String name, String price, int stock) {
        Product product = new Product(id, name, new BigDecimal(price), stock);
        products.put(id, product);
    }
}
