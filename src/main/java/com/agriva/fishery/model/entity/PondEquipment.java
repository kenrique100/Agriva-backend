package com.agriva.fishery.model.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "pond_equipment")
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class PondEquipment {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name="farm_id", nullable=false)
    private UUID farmId;

    @Column(name="pond_id")
    private UUID pondId;

    @Column(nullable=false, length=120)
    private String name;

    @Column(name="equipment_type", nullable=false, length=40)
    private String equipmentType;

    @Column(name="power_kw", precision=10, scale=4)
    private BigDecimal powerKw;

    @Column(name="purchase_cost", precision=19, scale=4)
    private BigDecimal purchaseCost;

    @Column(name="purchase_currency", length=3)
    private String purchaseCurrency;

    @Column(name="purchase_date")
    private LocalDate purchaseDate;

    @Column(name="depreciation_months")
    private Integer depreciationMonths;

    @Column(name="next_service_on")
    private LocalDate nextServiceOn;

    @Column(nullable=false, length=20)
    @Builder.Default
    private String status = "ACTIVE";

    @Column(name="voided_at")
    private LocalDateTime voidedAt;

    @Column(name="created_by_user_id")
    private UUID createdByUserId;

    @CreationTimestamp @Column(name="created_at", updatable=false)
    private LocalDateTime createdAt;
}