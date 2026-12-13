package com.agriva.feeding.utils;

import com.agriva.feeding.calculator.OptimizationInput;
import com.agriva.feeding.model.dto.request.FormulationRequest;
import com.agriva.feeding.model.entity.Ingredient;
import com.agriva.feeding.model.entity.IngredientApplicability;
import com.agriva.feeding.model.entity.IngredientStock;
import com.agriva.feeding.model.enums.IngredientUnit;
import com.agriva.feeding.model.enums.NutrientCode;
import com.agriva.feeding.repository.IngredientApplicabilityRepository;
import com.agriva.feeding.service.IngredientNutrientService;
import com.agriva.feeding.service.SpeciesRequirementService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class OptimizationInputAssembler {

    private static final BigDecimal NO_LIMIT_PCT = new BigDecimal("100");
    private static final int DENSITY_SCALE = 8;

    private final IngredientNutrientService ingredientNutrientService;
    private final SpeciesRequirementService speciesRequirementService;
    private final IngredientApplicabilityRepository applicabilityRepository;

    public OptimizationInput assemble(FormulationRequest request,
                                      List<Ingredient> ingredients,
                                      Map<UUID, IngredientStock> stockById,
                                      UUID farmId) {
        if (request.getConsumerType() == null
                || request.getTargetSpecies() == null
                || request.getTargetQuantityKg() == null
                || request.getTargetQuantityKg().signum() <= 0) {
            return null;
        }

        Map<NutrientCode, SpeciesRequirementService.NutrientTarget> requirementTargets =
                speciesRequirementService.resolve(
                        request.getConsumerType(),
                        request.getTargetSpecies(),
                        request.getProductionType(),
                        request.getGrowthStage());

        Map<NutrientCode, BigDecimal> nutrientTargetsPct = requirementTargets.entrySet().stream()
                .filter(e -> e.getValue() != null && e.getValue().target() != null)
                .collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().target()));

        if (nutrientTargetsPct.isEmpty()) {
            log.debug("No resolvable nutrient targets for consumerType={}, species={}, "
                            + "productionType={}, growthStage={} — optimizer skipped",
                    request.getConsumerType(), request.getTargetSpecies(),
                    request.getProductionType(), request.getGrowthStage());
            return null;
        }

        List<OptimizationInput.Candidate> candidates = new ArrayList<>();
        for (Ingredient ing : ingredients) {
            IngredientStock stock = stockById.get(ing.getId());
            BigDecimal onHand = stock == null || stock.getQuantityOnHand() == null
                    ? BigDecimal.ZERO : stock.getQuantityOnHand();
            if (onHand.signum() <= 0) continue;

            BigDecimal availableKg;
            BigDecimal costPerKg;
            if (ing.getUnit() == IngredientUnit.KG) {
                availableKg = onHand;
                costPerKg = ing.getCostPerUnit();
            } else if (ing.getUnit() == IngredientUnit.L) {
                BigDecimal density = ing.getDensityKgPerL();
                if (density == null || density.signum() <= 0) {
                    log.debug("Skipping liquid ingredient {} ('{}') — no density configured",
                            ing.getId(), ing.getName());
                    continue;
                }
                availableKg = onHand.multiply(density);
                costPerKg = ing.getCostPerUnit() == null ? null
                        : ing.getCostPerUnit().divide(density, DENSITY_SCALE, RoundingMode.HALF_UP);
            } else {
                continue;
            }

            BigDecimal maxInclusionPct = resolveMaxInclusion(ing.getId(), request);
            if (maxInclusionPct == null) {
                continue;
            }

            Map<NutrientCode, BigDecimal> nutrientProfile =
                    ingredientNutrientService.resolveForIngredient(ing.getId());

            candidates.add(new OptimizationInput.Candidate(
                    ing.getId(),
                    ing.getName(),
                    ing.getUnit().name(),
                    availableKg,
                    costPerKg,
                    nutrientProfile,
                    maxInclusionPct,
                    ing.getDensityKgPerL()));
        }

        if (candidates.isEmpty()) {
            log.debug("Optimizer candidate list is empty for farm {}", farmId);
            return null;
        }

        return new OptimizationInput(
                farmId,
                request.getConsumerType(),
                request.getTargetSpecies(),
                request.getProductionType(),
                request.getGrowthStage(),
                request.getTargetQuantityKg(),
                nutrientTargetsPct,
                candidates);
    }

    private BigDecimal resolveMaxInclusion(UUID ingredientId, FormulationRequest request) {
        List<IngredientApplicability> all = applicabilityRepository.findByIngredientId(ingredientId);
        if (all.isEmpty()) {
            return NO_LIMIT_PCT;
        }
        List<IngredientApplicability> matching = all.stream()
                .filter(a -> a.getConsumerType() == request.getConsumerType())
                .filter(a -> a.getSpeciesCode() == null
                        || a.getSpeciesCode().equalsIgnoreCase(request.getTargetSpecies()))
                .filter(a -> a.getProductionType() == null
                        || request.getProductionType() == null
                        || a.getProductionType().equalsIgnoreCase(request.getProductionType()))
                .filter(a -> a.getGrowthStage() == null
                        || request.getGrowthStage() == null
                        || a.getGrowthStage().equalsIgnoreCase(request.getGrowthStage()))
                .toList();
        if (matching.isEmpty()) {
            return null;
        }
        return matching.stream()
                .map(IngredientApplicability::getMaxInclusionPct)
                .filter(Objects::nonNull)
                .min(BigDecimal::compareTo)
                .orElse(NO_LIMIT_PCT);
    }
}