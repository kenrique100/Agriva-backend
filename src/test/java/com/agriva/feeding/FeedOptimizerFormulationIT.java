package com.agriva.feeding;

import com.agriva.feeding.calculator.FormulationMode;
import com.agriva.feeding.model.dto.request.FormulationRequest;
import com.agriva.feeding.model.dto.response.FormulationResponse;
import com.agriva.feeding.model.entity.Ingredient;
import com.agriva.feeding.model.entity.IngredientNutrientProfile;
import com.agriva.feeding.model.entity.IngredientStock;
import com.agriva.feeding.model.entity.SpeciesRequirementProfile;
import com.agriva.feeding.model.enums.IngredientUnit;
import com.agriva.feeding.model.enums.NutrientCode;
import com.agriva.feeding.model.enums.NutrientVerificationStatus;
import com.agriva.feeding.port.ConsumerType;
import com.agriva.feeding.repository.IngredientNutrientProfileRepository;
import com.agriva.feeding.repository.IngredientRepository;
import com.agriva.feeding.repository.IngredientStockRepository;
import com.agriva.feeding.repository.SpeciesRequirementProfileRepository;
import com.agriva.feeding.service.FormulationService;
import com.agriva.shared.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class FeedOptimizerFormulationIT {

    @Autowired private FormulationService formulationService;
    @Autowired private IngredientRepository ingredientRepository;
    @Autowired private IngredientStockRepository stockRepository;
    @Autowired private IngredientNutrientProfileRepository nutrientProfileRepo;
    @Autowired private SpeciesRequirementProfileRepository speciesRequirementRepo;

    private void createIngredient(UUID farmId, String name,
                                  String costPerUnit, String cpPct) {
        Ingredient ingredient = Ingredient.builder()
                .farmId(farmId)
                .name(name + " " + UUID.randomUUID())
                .unit(IngredientUnit.KG)
                .costPerUnit(new BigDecimal(costPerUnit))
                .crudeProteinPct(new BigDecimal(cpPct))
                .build();
        Ingredient saved = ingredientRepository.saveAndFlush(ingredient);

        stockRepository.saveAndFlush(IngredientStock.builder()
                .farmId(farmId)
                .ingredientId(saved.getId())
                .unit(IngredientUnit.KG)
                .quantityOnHand(new BigDecimal("1000"))
                .build());

        nutrientProfileRepo.saveAndFlush(IngredientNutrientProfile.builder()
                .ingredientId(saved.getId())
                .nutrientCode(NutrientCode.CRUDE_PROTEIN)
                .nutrientValue(new BigDecimal(cpPct))
                .unit("%")
                .verificationStatus(NutrientVerificationStatus.VERIFIED)
                .effectiveFrom(LocalDate.now().minusDays(30))
                .build());
    }

    @Test
    void algorithmModeUsesOptimizerWhenNoTemplateProvided() {
        UUID farmId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        createIngredient(farmId, "Soya Optimizer Test", "1.00", "44.0");
        createIngredient(farmId, "Maize Optimizer Test", "0.50", "9.0");

        speciesRequirementRepo.saveAndFlush(SpeciesRequirementProfile.builder()
                .consumerType(ConsumerType.POULTRY)
                .speciesCode("CHICKEN")
                .productionType("MEAT")
                .growthStage("STARTER")
                .nutrientCode(NutrientCode.CRUDE_PROTEIN)
                .minimumValue(new BigDecimal("18"))
                .targetValue(new BigDecimal("20"))
                .maximumValue(new BigDecimal("22"))
                .unit("%")
                .effectiveFrom(LocalDate.now().minusDays(30))
                .verificationStatus(NutrientVerificationStatus.VERIFIED)
                .build());

        FormulationRequest req = new FormulationRequest();
        req.setName("Optimizer IT " + UUID.randomUUID());
        req.setTargetSpecies("CHICKEN");
        req.setMode(FormulationMode.ALGORITHM);
        req.setTargetQuantityKg(new BigDecimal("100"));
        req.setConsumerType(ConsumerType.POULTRY);
        req.setProductionType("MEAT");
        req.setGrowthStage("STARTER");

        FormulationResponse resp =
                formulationService.createFormulation(req, farmId, userId);

        assertThat(resp.getAlgorithmVersion())
                .isEqualTo("agriva-multi-nutrient-optimizer-v1");
        assertThat(resp.getLines()).isNotEmpty();
        assertThat(resp.getTotalKg()).isEqualByComparingTo("100");

        BigDecimal totalPct = resp.getLines().stream()
                .map(FormulationResponse.Line::getPercentage)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(totalPct.setScale(0, RoundingMode.HALF_UP))
                .isEqualByComparingTo("100");

        BigDecimal computedCp = resp.getComputedCpValue();
        assertThat(computedCp).isNotNull();
        assertThat(computedCp).isGreaterThanOrEqualTo(new BigDecimal("18"));
    }

    @Test
    void algorithmModeWithoutTemplateOrRequirementsFailsFast() {
        UUID farmId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        createIngredient(farmId, "Any Ingredient", "1.00", "44.0");

        FormulationRequest req = new FormulationRequest();
        req.setName("No Req IT " + UUID.randomUUID());
        req.setTargetSpecies("UNKNOWN_SPECIES");
        req.setMode(FormulationMode.ALGORITHM);
        req.setTargetQuantityKg(new BigDecimal("100"));
        req.setConsumerType(ConsumerType.OTHER);

        assertThatThrownBy(() -> formulationService.createFormulation(req, farmId, userId))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("ALGORITHM mode requires either a formulaTemplateId");
    }
}