package com.cloudcart.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * A product and its current stock level, kept in the same row so that stock
 * reads/writes for a product are covered by a single row lock / version
 * check instead of a join across two tables.
 *
 * Concurrency: {@code version} is a JPA optimistic-locking column. Whenever
 * two requests try to update the same product's quantity at once, the
 * second write to commit fails with an ObjectOptimisticLockingFailureException
 * instead of silently overwriting the first — see
 * {@link com.cloudcart.service.ProductService#adjustInventory} for the
 * retry loop that handles this.
 */
@Entity
@Table(
    name = "products",
    indexes = {
        @Index(name = "idx_products_name", columnList = "name"),
        @Index(name = "idx_products_category", columnList = "category"),
        @Index(name = "idx_products_sku", columnList = "sku", unique = true)
    }
)
@Getter
@Setter
@NoArgsConstructor
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 40, unique = true)
    private String sku;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(length = 2000)
    private String description;

    @Column(nullable = false, length = 100)
    private String category;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(nullable = false)
    private Integer quantity = 0;

    @Version
    private Long version;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }
}
