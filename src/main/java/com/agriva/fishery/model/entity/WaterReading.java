package com.agriva.fishery.model.entity;

import com.agriva.fishery.model.enums.WaterSource;
import com.agriva.fishery.model.enums.WaterStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "water_reading")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WaterReading {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "farm_id", nullable = false)
    private UUID farmId;

    @Column(name = "pond_id", nullable = false)
    private UUID pondId;

    @Column(name = "measured_at", nullable = false)
    private LocalDateTime measuredAt;

    @Column(nullable = false, length = 20)
    private String session;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private WaterSource source;

    @Column(name = "temperature_c", precision = 10, scale = 4)
    private BigDecimal temperatureC;

    @Column(name = "dissolved_oxygen_mg_l", precision = 10, scale = 4)
    private BigDecimal dissolvedOxygenMgL;

    @Column(precision = 10, scale = 4)
    private BigDecimal ph;

    @Column(name = "ammonia_mg_l", precision = 10, scale = 4)
    private BigDecimal ammoniaMgL;

    @Column(name = "nitrite_mg_l", precision = 10, scale = 4)
    private BigDecimal nitriteMgL;

    @Column(name = "nitrate_mg_l", precision = 10, scale = 4)
    private BigDecimal nitrateMgL;

    @Column(name = "alkalinity_mg_l", precision = 10, scale = 4)
    private BigDecimal alkalinityMgL;

    @Column(name = "hardness_mg_l", precision = 10, scale = 4)
    private BigDecimal hardnessMgL;

    @Column(name = "salinity_ppt", precision = 10, scale = 4)
    private BigDecimal salinityPpt;

    @Column(name = "turbidity_ntu", precision = 10, scale = 4)
    private BigDecimal turbidityNtu;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private WaterStatus status;

    @Column(length = 500)
    private String notes;

    @Column(name = "voided_at")
    private LocalDateTime voidedAt;

    @Column(name = "void_reason", length = 500)
    private String voidReason;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}