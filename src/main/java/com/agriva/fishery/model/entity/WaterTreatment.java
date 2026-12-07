package com.agriva.fishery.model.entity;

import com.agriva.fishery.model.enums.WaterTreatmentType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "water_treatment")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WaterTreatment {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "farm_id", nullable = false)
    private UUID farmId;

    @Column(name = "pond_id", nullable = false)
    private UUID pondId;

    @Enumerated(EnumType.STRING)
    @Column(name = "treatment_type", nullable = false, length = 40)
    private WaterTreatmentType treatmentType;

    @Column(name = "product_name", length = 120)
    private String productName;

    @Column(precision = 10, scale = 4)
    private BigDecimal dose;

    @Column(name = "dose_unit", length = 20)
    private String doseUnit;

    @Column(length = 200)
    private String purpose;

    @Column(name = "applied_at", nullable = false)
    private LocalDateTime appliedAt;

    @Column(name = "withdrawal_days")
    private Integer withdrawalDays;

    @Column(name = "cost_amount", precision = 19, scale = 4)
    private BigDecimal costAmount;

    @Column(name = "cost_currency", length = 3)
    private String costCurrency;

    @Column(name = "cost_booking_status", length = 20)
    private String costBookingStatus;

    @Column(name = "voided_at")
    private LocalDateTime voidedAt;

    @Column(name = "void_reason", length = 500)
    private String voidReason;

    @Column(name = "applied_by_user_id")
    private UUID appliedByUserId;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    public LocalDateTime withdrawalEndsAt() {
        if (withdrawalDays == null || withdrawalDays <= 0 || appliedAt == null) return null;
        return appliedAt.plusDays(withdrawalDays);
    }
}