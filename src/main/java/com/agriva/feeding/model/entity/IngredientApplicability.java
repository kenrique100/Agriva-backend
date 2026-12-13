package com.agriva.feeding.model.entity;

import com.agriva.feeding.port.ConsumerType;
import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

@Entity
@Table(name = "ingredient_applicability")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IngredientApplicability {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "ingredient_id", nullable = false)
    private UUID ingredientId;

    @Enumerated(EnumType.STRING)
    @Column(name = "consumer_type", nullable = false, length = 20)
    private ConsumerType consumerType;

    @Column(name = "species_code", length = 50)
    private String speciesCode;

    @Column(name = "production_type", length = 30)
    private String productionType;

    @Column(name = "growth_stage", length = 30)
    private String growthStage;

    @Column(name = "min_inclusion_pct", precision = 7, scale = 4)
    private java.math.BigDecimal minInclusionPct;

    @Column(name = "max_inclusion_pct", precision = 7, scale = 4)
    private java.math.BigDecimal maxInclusionPct;
}