package com.agriva.feeding.model.entity;

import com.agriva.feeding.port.ConsumerType;
import com.agriva.shared.models.entity.AuditableEntity;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "demand_forecast")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DemandForecast extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "farm_id", nullable = false)
    private UUID farmId;

    @Column(name = "pond_id")
    private UUID pondId;

    @Column(name = "house_id")
    private UUID houseId;

    @Column(name = "fishery_batch_id")
    private UUID fisheryBatchId;

    @Enumerated(EnumType.STRING)
    @Column(name = "consumer_type", length = 20)
    private ConsumerType consumerType;

    @Column(nullable = false, length = 50)
    private String species;

    @Column(name = "production_type", length = 30)
    private String productionType;

    @Column(name = "growth_stage", length = 30)
    private String growthStage;

    @Column(name = "number_of_head", nullable = false)
    private Long numberOfHead;

    @Column(name = "initial_weight_kg", nullable = false, precision = 19, scale = 4)
    private BigDecimal initialWeightKg;

    @Column(name = "target_weight_kg", nullable = false, precision = 19, scale = 4)
    private BigDecimal targetWeightKg;

    @Column(name = "water_temperature_c", precision = 6, scale = 2)
    private BigDecimal waterTemperatureC;

    @Column(name = "target_cp_value", precision = 6, scale = 2)
    private BigDecimal targetCpValue;

    @Column(name = "formula_template_id")
    private UUID formulaTemplateId;

    @Column(name = "total_feed_kg", nullable = false, precision = 19, scale = 4)
    private BigDecimal totalFeedKg;

    @Column(name = "total_days", nullable = false)
    private Integer totalDays;

    @Column(name = "average_daily_feed_kg", nullable = false, precision = 19, scale = 4)
    private BigDecimal averageDailyFeedKg;

    @Column(name = "algorithm_version", nullable = false, length = 50)
    private String algorithmVersion;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    @Column(name = "computed_cp_value", precision = 6, scale = 2)
    private BigDecimal computedCpValue;

    @Column(name = "nutrient_summary_json", columnDefinition = "TEXT")
    private String nutrientSummaryJson;

    @Column(name = "forecast_period_days")
    private Integer forecastPeriodDays;

    @Column(name = "assumptions_json", columnDefinition = "TEXT")
    private String assumptionsJson;

    @Column(name = "weekly_breakdown_json", columnDefinition = "TEXT")
    private String weeklyBreakdownJson;

    @Column(name = "monthly_breakdown_json", columnDefinition = "TEXT")
    private String monthlyBreakdownJson;

    @Column(name = "feed_shortage_flag", nullable = false)
    @Builder.Default
    private boolean feedShortageFlag = false;

    @Column(name = "estimated_available_kg", precision = 19, scale = 4)
    private BigDecimal estimatedAvailableKg;

    @Version
    @Column(nullable = false)
    private Long version;
}