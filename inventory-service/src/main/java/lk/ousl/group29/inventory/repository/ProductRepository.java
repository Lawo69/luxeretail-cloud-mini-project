package lk.ousl.group29.inventory.repository;

import lk.ousl.group29.inventory.model.Product;

import java.util.List;
import java.util.Optional;

public interface ProductRepository {

    List<Product> findAll();

    Optional<Product> findById(String productId);

    Product create(Product product);
}
