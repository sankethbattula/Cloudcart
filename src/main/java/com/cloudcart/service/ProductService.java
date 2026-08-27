package com.cloudcart.service;

import com.cloudcart.dto.InventoryAdjustRequest;
import com.cloudcart.dto.ProductRequest;
import com.cloudcart.dto.ProductResponse;
import com.cloudcart.entity.Product;
import com.cloudcart.exception.DuplicateSkuException;
import com.cloudcart.exception.ProductNotFoundException;
import com.cloudcart.repository.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);

    /** How many times to retry an inventory update if it loses a concurrent-write race. */
    private static final int MAX_RETRIES = 3;

    private final ProductRepository repository;
    private final InventoryUpdater inventoryUpdater;

    public ProductService(ProductRepository repository, InventoryUpdater inventoryUpdater) {
        this.repository = repository;
        this.inventoryUpdater = inventoryUpdater;
    }

    @Transactional
    public ProductResponse create(ProductRequest request) {
        if (repository.existsBySku(request.getSku())) {
            throw new DuplicateSkuException(request.getSku());
        }
        Product product = new Product();
        applyRequest(product, request);
        Product saved = repository.save(product);
        log.info("Created product id={} sku={}", saved.getId(), saved.getSku());
        return ProductResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public ProductResponse getById(Long id) {
        return ProductResponse.from(findOrThrow(id));
    }

    @Transactional(readOnly = true)
    public Page<ProductResponse> search(String name, String category, Pageable pageable) {
        return repository.search(name, category, pageable).map(ProductResponse::from);
    }

    @Transactional
    public ProductResponse update(Long id, ProductRequest request) {
        Product product = findOrThrow(id);
        applyRequest(product, request);
        Product saved = repository.save(product);
        return ProductResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public boolean isAvailable(Long id, int requiredQuantity) {
        Product product = findOrThrow(id);
        return product.getQuantity() != null && product.getQuantity() >= requiredQuantity;
    }

    /**
     * Applies a signed stock change (negative to reserve, positive to
     * release/restock) safely under concurrent access.
     *
     * Why a retry loop and not just @Transactional: two requests can both
     * read the same product (same version), then both try to commit an
     * update. JPA's optimistic locking (the @Version column on Product)
     * makes the SECOND commit fail with OptimisticLockingFailureException
     * instead of silently clobbering the first write or overselling stock.
     * Retrying re-reads the fresh row and re-applies the delta, so the
     * caller doesn't have to deal with transient conflicts themselves.
     */
    public ProductResponse adjustInventory(Long id, InventoryAdjustRequest request) {
        int attempt = 0;
        while (true) {
            attempt++;
            try {
                return inventoryUpdater.apply(id, request.getDelta());
            } catch (OptimisticLockingFailureException ex) {
                if (attempt >= MAX_RETRIES) {
                    log.warn("Giving up adjusting inventory for product {} after {} attempts", id, attempt);
                    throw ex;
                }
                log.debug("Retrying inventory adjustment for product {} (attempt {})", id, attempt + 1);
            }
        }
    }

    private Product findOrThrow(Long id) {
        return repository.findById(id).orElseThrow(() -> new ProductNotFoundException(id));
    }

    private void applyRequest(Product product, ProductRequest request) {
        product.setSku(request.getSku());
        product.setName(request.getName());
        product.setDescription(request.getDescription());
        product.setCategory(request.getCategory());
        product.setPrice(request.getPrice());
        if (product.getId() == null) {
            product.setQuantity(request.getQuantity());
        }
    }
}
