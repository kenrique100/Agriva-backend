package com.agriva.fishery.model.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "water_threshold")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WaterThreshold {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "farm_id")
    private UUID farmId;

    @Column(nullable = false, length = 50)
    private String species;

    @Column(nullable = false, length = 30)
    private String stage;

    @Column(nullable = false, length = 40)
    private String parameter;

    @Column(name = "optimal_min", precision = 10, scale = 4)
    private BigDecimal optimalMin;

    @Column(name = "optimal_max", precision = 10, scale = 4)
    private BigDecimal optimalMax;

    @Column(name = "warning_min", precision = 10, scale = 4)
    private BigDecimal warningMin;

    @Column(name = "warning_max", precision = 10, scale = 4)
    private BigDecimal warningMax;

    @Column(name = "critical_min", precision = 10, scale = 4)
    private BigDecimal criticalMin;

    @Column(name = "critical_max", precision = 10, scale = 4)
    private BigDecimal criticalMax;

    @Column(length = 20)
    private String unit;

    @Column(name = "needs_review", nullable = false)
    @Builder.Default
    private boolean needsReview = false;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}