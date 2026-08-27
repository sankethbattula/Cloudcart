package com.cloudcart.controller;

import com.cloudcart.dto.InventoryAdjustRequest;
import com.cloudcart.dto.ProductRequest;
import com.cloudcart.dto.ProductResponse;
import com.cloudcart.service.ProductService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService service;

    public ProductController(ProductService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody ProductRequest request) {
        ProductResponse created = service.create(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/{id}")
    public ProductResponse getById(@PathVariable Long id) {
        return service.getById(id);
    }

    @GetMapping
    public Page<ProductResponse> search(
        @RequestParam(required = false) String name,
        @RequestParam(required = false) String category,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(page, size);
        return service.search(name, category, pageable);
    }

    @PutMapping("/{id}")
    public ProductResponse update(@PathVariable Long id, @Valid @RequestBody ProductRequest request) {
        return service.update(id, request);
    }

    @GetMapping("/{id}/availability")
    public Map<String, Object> availability(@PathVariable Long id, @RequestParam(defaultValue = "1") int quantity) {
        boolean available = service.isAvailable(id, quantity);
        return Map.of("productId", id, "requestedQuantity", quantity, "available", available);
    }

    /**
     * Applies a signed stock change. Used directly by admins to restock, and
     * called by OrderFlow (with a negative delta) to reserve stock when an
     * order is placed, or a positive delta to release it if the order fails.
     */
    @PatchMapping("/{id}/inventory")
    public ProductResponse adjustInventory(@PathVariable Long id, @Valid @RequestBody InventoryAdjustRequest request) {
        return service.adjustInventory(id, request);
    }
}
