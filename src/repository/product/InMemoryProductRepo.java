package repository.product;

import models.Product;
import java.util.*;

public class InMemoryProductRepo implements ProductRepo {
    private final Map<String, Product> products = new HashMap<>();

    @Override
    public List<Product> findAll() {
        return new ArrayList<>(products.values());
    }

    @Override
    public Optional<Product> findById(String productId) {
        return Optional.ofNullable(products.get(productId));
    }

    @Override
    public Product save(Product product) {
        products.put(product.getProductId(), product);
        return product;
    }
}
