package com.cloudcart.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

/**
 * delta is signed: negative to reserve/decrement stock (e.g. an order being
 * placed), positive to release/restock it (e.g. an order being cancelled).
 */
@Getter
@Setter
public class InventoryAdjustRequest {

    @NotNull
    private Integer delta;

    private String reason;
}
