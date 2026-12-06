package com.agriva.fishery.model.dto.request;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class AdjustStockRequest {

    @NotBlank(message = "Species is required")
    @Size(max = 50)
    private String species;

    /** Signed change (e.g. -50 for a write-down). Exactly one of
     *  {@code deltaQuantity} / {@code newQuantity} must be supplied. */
    private Long deltaQuantity;

    /** New absolute quantity. Exactly one of
     *  {@code deltaQuantity} / {@code newQuantity} must be supplied. */
    @Min(value = 0, message = "New quantity must be >= 0")
    private Long newQuantity;

    @NotBlank(message = "Reason is required")
    @Size(min = 4, max = 500, message = "Reason must be 4-500 characters")
    private String reason;

    /** Optimistic-locking version of the stock row (optional). */
    private Long expectedVersion;
}