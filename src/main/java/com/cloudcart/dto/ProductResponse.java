package com.cloudcart.dto;

import com.cloudcart.entity.Product;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
public class ProductResponse {
    private Long id;
    private String sku;
    private String name;
    private String description;
    private String category;
    private BigDecimal price;
    private Integer quantity;
    private boolean inStock;
    private Instant updatedAt;

    public static ProductResponse from(Product p) {
        ProductResponse r = new ProductResponse();
        r.setId(p.getId());
        r.setSku(p.getSku());
        r.setName(p.getName());
        r.setDescription(p.getDescription());
        r.setCategory(p.getCategory());
        r.setPrice(p.getPrice());
        r.setQuantity(p.getQuantity());
        r.setInStock(p.getQuantity() != null && p.getQuantity() > 0);
        r.setUpdatedAt(p.getUpdatedAt());
        return r;
    }
}
