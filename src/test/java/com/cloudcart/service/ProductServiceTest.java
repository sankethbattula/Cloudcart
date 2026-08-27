package com.cloudcart.service;

import com.cloudcart.dto.InventoryAdjustRequest;
import com.cloudcart.dto.ProductRequest;
import com.cloudcart.dto.ProductResponse;
import com.cloudcart.exception.InsufficientStockException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class ProductServiceTest {

    @Autowired
    private ProductService productService;

    private ProductResponse createProduct(int quantity) {
        ProductRequest request = new ProductRequest();
        request.setSku("SKU-" + System.nanoTime());
        request.setName("Test Widget");
        request.setDescription("A widget for testing");
        request.setCategory("widgets");
        request.setPrice(new BigDecimal("9.99"));
        request.setQuantity(quantity);
        return productService.create(request);
    }

    @Test
    void adjustInventory_decrementsStock() {
        ProductResponse product = createProduct(10);

        InventoryAdjustRequest request = new InventoryAdjustRequest();
        request.setDelta(-3);
        request.setReason("test purchase");

        ProductResponse updated = productService.adjustInventory(product.getId(), request);

        assertEquals(7, updated.getQuantity());
    }

    @Test
    void adjustInventory_rejectsOverselling() {
        ProductResponse product = createProduct(2);

        InventoryAdjustRequest request = new InventoryAdjustRequest();
        request.setDelta(-5);

        assertThrows(InsufficientStockException.class,
            () -> productService.adjustInventory(product.getId(), request));
    }

    @Test
    void adjustInventory_survivesConcurrentDecrements() throws InterruptedException {
        // 20 threads each try to buy 1 unit of a product that only has 10 in
        // stock. Exactly 10 should succeed and 10 should fail with
        // InsufficientStockException -- none should silently oversell, and
        // none should be lost due to a lost-update race.
        int startingStock = 10;
        int concurrentBuyers = 20;
        ProductResponse product = createProduct(startingStock);

        ExecutorService pool = Executors.newFixedThreadPool(concurrentBuyers);
        CountDownLatch ready = new CountDownLatch(concurrentBuyers);
        CountDownLatch go = new CountDownLatch(1);
        AtomicInteger succeeded = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();

        for (int i = 0; i < concurrentBuyers; i++) {
            pool.submit(() -> {
                try {
                    ready.countDown();
                    go.await();
                    InventoryAdjustRequest request = new InventoryAdjustRequest();
                    request.setDelta(-1);
                    productService.adjustInventory(product.getId(), request);
                    succeeded.incrementAndGet();
                } catch (InsufficientStockException ex) {
                    rejected.incrementAndGet();
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
            });
        }

        ready.await();
        go.countDown();
        pool.shutdown();
        pool.awaitTermination(30, java.util.concurrent.TimeUnit.SECONDS);

        assertEquals(startingStock, succeeded.get(), "exactly as many buys should succeed as there was stock");
        assertEquals(concurrentBuyers - startingStock, rejected.get());

        ProductResponse finalState = productService.getById(product.getId());
        assertEquals(0, finalState.getQuantity(), "final stock should never go negative or be miscounted");
    }
}
