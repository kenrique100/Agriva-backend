package com.agriva.feeding;

import com.agriva.feeding.model.entity.SpeciesRequirementProfile;
import com.agriva.feeding.model.enums.NutrientCode;
import com.agriva.feeding.port.ConsumerType;
import com.agriva.feeding.repository.SpeciesRequirementProfileRepository;
import com.agriva.feeding.service.SpeciesRequirementService;
import com.agriva.feeding.service.impl.SpeciesRequirementServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

class SpeciesRequirementServiceImplTest {

    private SpeciesRequirementProfileRepository repo;
    private SpeciesRequirementServiceImpl service;

    @BeforeEach
    void setUp() {
        repo = Mockito.mock(SpeciesRequirementProfileRepository.class);
        service = new SpeciesRequirementServiceImpl(repo);
    }

    private SpeciesRequirementProfile profile(NutrientCode code,
                                              String productionType,
                                              String growthStage,
                                              String target) {
        return SpeciesRequirementProfile.builder()
                .id(UUID.randomUUID())
                .consumerType(ConsumerType.POULTRY)
                .speciesCode("CHICKEN")
                .productionType(productionType)
                .growthStage(growthStage)
                .nutrientCode(code)
                .minimumValue(new BigDecimal(target).subtract(new BigDecimal("2")))
                .targetValue(new BigDecimal(target))
                .maximumValue(new BigDecimal(target).add(new BigDecimal("2")))
                .unit("%")
                .build();
    }

    @Test
    void noRowsReturnsEmptyMap() {
        when(repo.findApplicable(eq(ConsumerType.POULTRY), eq("CHICKEN"),
                eq("MEAT"), eq("STARTER"), any()))
                .thenReturn(List.of());

        Map<NutrientCode, SpeciesRequirementService.NutrientTarget> result =
                service.resolve(ConsumerType.POULTRY, "CHICKEN", "MEAT", "STARTER");

        assertThat(result).isEmpty();
    }

    @Test
    void moreSpecificProfileWins() {
        SpeciesRequirementProfile generic =
                profile(NutrientCode.CRUDE_PROTEIN, null, null, "18");
        SpeciesRequirementProfile meatStarter =
                profile(NutrientCode.CRUDE_PROTEIN, "MEAT", "STARTER", "22");

        when(repo.findApplicable(eq(ConsumerType.POULTRY), eq("CHICKEN"),
                eq("MEAT"), eq("STARTER"), any()))
                .thenReturn(List.of(generic, meatStarter));

        Map<NutrientCode, SpeciesRequirementService.NutrientTarget> result =
                service.resolve(ConsumerType.POULTRY, "CHICKEN", "MEAT", "STARTER");

        assertThat(result.get(NutrientCode.CRUDE_PROTEIN).target())
                .isEqualByComparingTo("22");
    }

    @Test
    void moreSpecificProfileWinsRegardlessOfInsertionOrder() {
        SpeciesRequirementProfile meatStarter =
                profile(NutrientCode.CRUDE_PROTEIN, "MEAT", "STARTER", "22");
        SpeciesRequirementProfile generic =
                profile(NutrientCode.CRUDE_PROTEIN, null, null, "18");

        when(repo.findApplicable(eq(ConsumerType.POULTRY), eq("CHICKEN"),
                eq("MEAT"), eq("STARTER"), any()))
                .thenReturn(List.of(meatStarter, generic));

        Map<NutrientCode, SpeciesRequirementService.NutrientTarget> result =
                service.resolve(ConsumerType.POULTRY, "CHICKEN", "MEAT", "STARTER");

        assertThat(result.get(NutrientCode.CRUDE_PROTEIN).target())
                .isEqualByComparingTo("22");
    }

    @Test
    void productionTypeOnlyBeatsGeneric() {
        SpeciesRequirementProfile generic =
                profile(NutrientCode.CRUDE_PROTEIN, null, null, "18");
        SpeciesRequirementProfile productionOnly =
                profile(NutrientCode.CRUDE_PROTEIN, "MEAT", null, "20");
        SpeciesRequirementProfile full =
                profile(NutrientCode.CRUDE_PROTEIN, "MEAT", "STARTER", "22");

        when(repo.findApplicable(eq(ConsumerType.POULTRY), eq("CHICKEN"),
                eq("MEAT"), eq("STARTER"), any()))
                .thenReturn(List.of(generic, productionOnly, full));

        Map<NutrientCode, SpeciesRequirementService.NutrientTarget> result =
                service.resolve(ConsumerType.POULTRY, "CHICKEN", "MEAT", "STARTER");

        assertThat(result.get(NutrientCode.CRUDE_PROTEIN).target())
                .isEqualByComparingTo("22");
    }

    @Test
    void distinctNutrientsResolvedIndependently() {
        SpeciesRequirementProfile cp =
                profile(NutrientCode.CRUDE_PROTEIN, "MEAT", "STARTER", "22");
        SpeciesRequirementProfile lysine = SpeciesRequirementProfile.builder()
                .id(UUID.randomUUID())
                .consumerType(ConsumerType.POULTRY)
                .speciesCode("CHICKEN")
                .productionType("MEAT")
                .growthStage("STARTER")
                .nutrientCode(NutrientCode.LYSINE)
                .targetValue(new BigDecimal("1.1"))
                .unit("%")
                .build();

        when(repo.findApplicable(eq(ConsumerType.POULTRY), eq("CHICKEN"),
                eq("MEAT"), eq("STARTER"), any()))
                .thenReturn(List.of(cp, lysine));

        Map<NutrientCode, SpeciesRequirementService.NutrientTarget> result =
                service.resolve(ConsumerType.POULTRY, "CHICKEN", "MEAT", "STARTER");

        assertThat(result).containsKeys(NutrientCode.CRUDE_PROTEIN, NutrientCode.LYSINE);
        assertThat(result.get(NutrientCode.LYSINE).target()).isEqualByComparingTo("1.1");
    }
}