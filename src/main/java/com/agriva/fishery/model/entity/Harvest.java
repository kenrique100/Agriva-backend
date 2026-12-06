package com.agriva.fishery.model.entity;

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

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}