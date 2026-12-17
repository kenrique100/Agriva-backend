package com.agriva.feeding.model.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "feed_formulation_forecast_line")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeedFormulationForecastLine {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "forecast_id", nullable = false)
    private UUID forecastId;

    @Column(name = "ingredient_id", nullable = false)
    private UUID ingredientId;

    @Column(name = "ingredient_name", length = 120)
    private String ingredientName;

    @Column(name = "crude_protein_pct", precision = 6, scale = 2)
    private BigDecimal crudeProteinPct;

    @Column(name = "inclusion_percent", nullable = false, precision = 7, scale = 4)
    private BigDecimal inclusionPercent;

    @Column(name = "calculated_quantity_kg", precision = 19, scale = 4)
    private BigDecimal calculatedQuantityKg;

    @Column(name = "ai_explanation", columnDefinition = "TEXT")
    private String aiExplanation;
}