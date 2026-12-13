package com.agriva.feeding.model.entity;

import com.agriva.feeding.model.enums.NutrientCode;
import com.agriva.feeding.model.enums.NutrientVerificationStatus;
import com.agriva.feeding.port.ConsumerType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "species_requirement_profile")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SpeciesRequirementProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "consumer_type", nullable = false, length = 20)
    private ConsumerType consumerType;

    @Column(name = "species_code", nullable = false, length = 50)
    private String speciesCode;

    @Column(name = "production_type", length = 30)
    private String productionType;

    @Column(name = "growth_stage", length = 30)
    private String growthStage;

    @Enumerated(EnumType.STRING)
    @Column(name = "nutrient_code", nullable = false, length = 40)
    private NutrientCode nutrientCode;

    @Column(name = "minimum_value", precision = 12, scale = 4)
    private BigDecimal minimumValue;

    @Column(name = "target_value", precision = 12, scale = 4)
    private BigDecimal targetValue;

    @Column(name = "maximum_value", precision = 12, scale = 4)
    private BigDecimal maximumValue;

    @Column(nullable = false, length = 20)
    private String unit;

    @Column(name = "effective_from")
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Column(name = "source_reference", length = 255)
    private String sourceReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 20)
    @Builder.Default
    private NutrientVerificationStatus verificationStatus = NutrientVerificationStatus.ESTIMATED;
}