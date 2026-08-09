package models;

import java.math.BigInteger;

public class Product {
    private final String productId;
    private final String productName;
    private final BigInteger price;
    private final String description;

    public Product(String productId, String productName, BigInteger price, String description) {
        this.productId = productId;
        this.productName = productName;
        this.price = price;
        this.description = description;
    }

    public String getProductId() {
        return productId;
    }

    public String getProductName() {
        return productName;
    }

    public BigInteger getPrice() {
        return price;
    }

    public String getDescription() {
        return description;
    }
}
