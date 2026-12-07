package com.agriva.fishery.model.entity;

import com.agriva.shared.models.enums.Currency;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity(name = "FisheryHarvest")
@Table(name = "harvest")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Harvest {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "farm_id", nullable = false)
    private UUID farmId;

    @Column(name = "pond_id", nullable = false)
    private UUID pondId;

    @Column(nullable = false, length = 50)
    private String species;

    @Column(nullable = false)
    private Long quantity;

    @Column(name = "total_weight_kg", precision = 14, scale = 3)
    private BigDecimal totalWeightKg;

    @Column(name = "harvested_at", nullable = false)
    private LocalDate harvestedAt;

    @Column(length = 100)
    private String buyer;

    @Column(length = 500)
    private String notes;

    @Column(name = "linked_income_id")
    private UUID linkedIncomeId;

    @Column(name = "override_withdrawal", nullable = false)
    @Builder.Default
    private boolean overrideWithdrawal = false;

    @Column(name = "override_reason", length = 500)
    private String overrideReason;

    // ── R3 Sale Fields ──
    @Column(name = "customer_name", length = 120)
    private String customerName;

    @Column(name = "unit_price", precision = 19, scale = 4)
    private BigDecimal unitPrice;

    @Enumerated(EnumType.STRING)
    @Column(name = "sale_currency", length = 3)
    private Currency saleCurrency;

    @Column(name = "sale_total", precision = 19, scale = 4)
    private BigDecimal saleTotal;

    @Column(name = "amount_received", precision = 19, scale = 4)
    private BigDecimal amountReceived;

    @Column(name = "income_booking_status", length = 40)
    private String incomeBookingStatus;

    @Column(name = "income_booking_error", length = 255)
    private String incomeBookingError;

    @Column(name = "avg_weight_g", precision = 14, scale = 3)
    private BigDecimal avgWeightG;

    @Column(name = "batch_id")
    private UUID batchId;

    @Column(name = "voided_at")
    private LocalDateTime voidedAt;

    @Column(name = "void_reason", length = 500)
    private String voidReason;

    @Column(name = "voided_by_user_id")
    private UUID voidedByUserId;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}