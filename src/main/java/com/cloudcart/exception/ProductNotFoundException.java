package com.cloudcart.exception;

public class ProductNotFoundException extends RuntimeException {
    public ProductNotFoundException(Long id) {
        super("Product not found: id=" + id);
    }

    public ProductNotFoundException(String sku) {
        super("Product not found: sku=" + sku);
    }
}
