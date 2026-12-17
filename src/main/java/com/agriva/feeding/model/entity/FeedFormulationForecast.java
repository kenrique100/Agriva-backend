package com.agriva.feeding.model.entity;

import com.agriva.feeding.model.enums.AiForecastStatus;
import com.agriva.feeding.port.ConsumerType;
import com.agriva.shared.models.entity.AuditableEntity;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "feed_formulation_forecast")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeedFormulationForecast extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "farm_id", nullable = false)
    private UUID farmId;

    @Enumerated(EnumType.STRING)
    @Column(name = "consumer_type", nullable = false, length = 20)
    private ConsumerType consumerType;

    @Column(name = "cohort_id")
    private UUID cohortId;

    @Column(nullable = false, length = 50)
    private String species;

    @Column(name = "production_type", length = 30)
    private String productionType;

    @Column(name = "growth_stage", length = 30)
    private String growthStage;

    @Column(name = "number_of_head")
    private Long numberOfHead;

    @Column(name = "initial_weight_kg", precision = 19, scale = 4)
    private BigDecimal initialWeightKg;

    @Column(name = "target_weight_kg", precision = 19, scale = 4)
    private BigDecimal targetWeightKg;

    @Column(name = "water_temperature_c", precision = 6, scale = 2)
    private BigDecimal waterTemperatureC;

    @Column(name = "target_cp_value", precision = 6, scale = 2)
    private BigDecimal targetCpValue;

    @Column(name = "target_quantity_kg", nullable = false, precision = 19, scale = 4)
    private BigDecimal targetQuantityKg;

    @Column(name = "formulation_name", length = 100)
    private String formulationName;

    @Column(name = "production_date")
    private LocalDate productionDate;

    @Column(name = "computed_cp_value", precision = 6, scale = 2)
    private BigDecimal computedCpValue;

    @Column(name = "growth_stages_json", columnDefinition = "TEXT")
    private String growthStagesJson;

    @Column(name = "total_requirements_json", columnDefinition = "TEXT")
    private String totalRequirementsJson;

    @Column(nullable = false, length = 40)
    private String provider;

    @Column(nullable = false, length = 60)
    private String model;

    @Column(name = "prompt_version", nullable = false, length = 20)
    private String promptVersion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AiForecastStatus status;

    @Column(name = "request_snapshot", columnDefinition = "TEXT")
    private String requestSnapshot;

    @Column(name = "response_snapshot", columnDefinition = "TEXT")
    private String responseSnapshot;

    @Column(name = "validation_result", columnDefinition = "TEXT")
    private String validationResult;

    @Column(name = "error_details", columnDefinition = "TEXT")
    private String errorDetails;

    @Column(name = "reject_reason", length = 500)
    private String rejectReason;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    @Column(name = "generated_at")
    private LocalDateTime generatedAt;

    @Column(name = "approved_by_user_id")
    private UUID approvedByUserId;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "produced_formulation_id")
    private UUID producedFormulationId;

    @Column(name = "produced_batch_id")
    private UUID producedBatchId;

    @Column(name = "retry_count", nullable = false)
    @Builder.Default
    private Integer retryCount = 0;

    @Version
    @Column(nullable = false)
    private Long version;
}