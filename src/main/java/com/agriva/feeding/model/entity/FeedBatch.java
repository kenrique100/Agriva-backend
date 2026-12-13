package com.agriva.feeding.model.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "feed_batch")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeedBatch {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "farm_id", nullable = false)
    private UUID farmId;

    @Column(name = "formulation_id", nullable = false)
    private UUID formulationId;

    @Column(name = "forecast_id")
    private UUID forecastId;

    @Column(name = "formulation_name", nullable = false, length = 100)
    private String formulationName;

    @Column(name = "produced_kg", nullable = false, precision = 19, scale = 4)
    private BigDecimal producedKg;

    @Column(name = "bag_size_kg", nullable = false, precision = 10, scale = 4)
    private BigDecimal bagSizeKg;

    @Column(name = "number_of_bags", nullable = false)
    private Integer numberOfBags;

    @Column(name = "bulk_remainder_kg", nullable = false, precision = 19, scale = 4)
    private BigDecimal bulkRemainderKg;

    @Column(name = "cost_total", precision = 19, scale = 4)
    private BigDecimal costTotal;

    @Column(name = "production_date", nullable = false)
    private LocalDate productionDate;

    @Column(length = 500)
    private String notes;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    @Column(name = "idempotency_key", length = 100)
    private String idempotencyKey;

    @Column(name = "lot_code", length = 100)
    private String lotCode;

    @Column(name = "remaining_quantity_kg", precision = 19, scale = 4)
    private BigDecimal remainingQuantityKg;

    @Column(name = "reserved_quantity_kg", nullable = false, precision = 19, scale = 4)
    @Builder.Default
    private BigDecimal reservedQuantityKg = BigDecimal.ZERO;

    @Column(name = "expiry_date")
    private LocalDate expiryDate;

    @Column(name = "quality_status", nullable = false, length = 20)
    @Builder.Default
    private String qualityStatus = "OK";

    @Column(name = "storage_location", length = 120)
    private String storageLocation;

    @Column(name = "production_status", nullable = false, length = 20)
    @Builder.Default
    private String productionStatus = "AVAILABLE";

    @Version
    @Column(nullable = false)
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) this.createdAt = LocalDateTime.now();
    }
}