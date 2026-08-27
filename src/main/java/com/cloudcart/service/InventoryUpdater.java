package com.cloudcart.service;

import com.cloudcart.dto.ProductResponse;
import com.cloudcart.entity.Product;
import com.cloudcart.exception.InsufficientStockException;
import com.cloudcart.exception.ProductNotFoundException;
import com.cloudcart.repository.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Holds the single transactional read-modify-write used to change a
 * product's stock. Kept as its own Spring bean (rather than a private
 * method on ProductService) so that @Transactional actually goes through
 * Spring's proxy — calling an @Transactional method on `this` from inside
 * the same class silently skips the proxy and the transaction never
 * applies, which is a common and easy-to-miss Spring gotcha.
 */
@Component
class InventoryUpdater {

    private static final Logger log = LoggerFactory.getLogger(InventoryUpdater.class);

    private final ProductRepository repository;

    InventoryUpdater(ProductRepository repository) {
        this.repository = repository;
    }

    @Transactional
    ProductResponse apply(Long id, int delta) {
        Product product = repository.findById(id).orElseThrow(() -> new ProductNotFoundException(id));
        int newQuantity = product.getQuantity() + delta;
        if (newQuantity < 0) {
            throw new InsufficientStockException(id, -delta, product.getQuantity());
        }
        product.setQuantity(newQuantity);
        Product saved = repository.save(product);
        log.info("Adjusted inventory for product {} by {} -> {}", id, delta, newQuantity);
        return ProductResponse.from(saved);
    }
}
