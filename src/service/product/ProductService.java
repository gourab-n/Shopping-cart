package service.product;

import models.Product;
import repository.product.ProductRepo;
import java.util.List;

public class ProductService {
    private final ProductRepo productRepo;

    public ProductService(ProductRepo productRepo) {
        this.productRepo = productRepo;
    }

    public List<Product> listProducts() {
        return productRepo.findAll();
    }

    public Product getProduct(String productId) {
        return productRepo.findById(productId)
            .orElseThrow(() -> new RuntimeException("Product not found: " + productId));
    }
}
