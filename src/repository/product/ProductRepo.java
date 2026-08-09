package repository.product;

import models.Product;
import java.util.List;
import java.util.Optional;

public interface ProductRepo {
    List<Product> findAll();
    Optional<Product> findById(String productId);
    Product save(Product product);
}
