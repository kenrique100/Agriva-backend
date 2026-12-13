package com.agriva.feeding.model.entity;

import com.agriva.feeding.model.enums.NutrientCode;
import com.agriva.feeding.model.enums.NutrientVerificationStatus;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "ingredient_nutrient_profile",
        uniqueConstraints = @UniqueConstraint(
                name = "ux_inp_ingredient_nutrient",
                columnNames = {"ingredient_id", "nutrient_code"}))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IngredientNutrientProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "ingredient_id", nullable = false)
    private UUID ingredientId;

    @Enumerated(EnumType.STRING)
    @Column(name = "nutrient_code", nullable = false, length = 40)
    private NutrientCode nutrientCode;

    @Column(name = "nutrient_value", nullable = false, precision = 12, scale = 4)
    private BigDecimal nutrientValue;

    @Column(name = "unit", nullable = false, length = 20)
    private String unit;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 20)
    @Builder.Default
    private NutrientVerificationStatus verificationStatus = NutrientVerificationStatus.ESTIMATED;

    @Column(name = "source_reference", length = 255)
    private String sourceReference;

    @Column(name = "effective_from")
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;
}