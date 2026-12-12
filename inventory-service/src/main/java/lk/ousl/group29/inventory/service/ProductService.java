package lk.ousl.group29.inventory.service;

import lk.ousl.group29.inventory.exception.ProductNotFoundException;
import lk.ousl.group29.inventory.model.Product;
import lk.ousl.group29.inventory.repository.ProductRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ProductService {

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    public List<Product> getAllProducts() {
        return productRepository.findAll();
    }

    public Product getProduct(String productId) {
        return productRepository.findById(productId)
                .orElseThrow(() -> new ProductNotFoundException(productId));
    }

    public Product createProduct(Product product) {
        return productRepository.create(product);
    }
}
