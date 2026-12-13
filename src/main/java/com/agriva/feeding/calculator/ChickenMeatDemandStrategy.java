package com.agriva.feeding.calculator;

import com.agriva.feeding.port.ConsumerType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
public class ChickenMeatDemandStrategy extends AbstractPoultryDemandStrategy {

    private static final SpeciesGrowthProfile PROFILE = new SpeciesGrowthProfile(
            "agriva-chicken-meat-v1",
            "Chicken grow-out (meat)",
            List.of(
                    new SpeciesGrowthProfile.Stage("STARTER", 14,
                            new BigDecimal("0.040"), new BigDecimal("0.400"),
                            new BigDecimal("0.025"), 4),
                    new SpeciesGrowthProfile.Stage("GROWER", 21,
                            new BigDecimal("0.400"), new BigDecimal("1.300"),
                            new BigDecimal("0.090"), 3),
                    new SpeciesGrowthProfile.Stage("FINISHER", 14,
                            new BigDecimal("1.300"), new BigDecimal("2.500"),
                            new BigDecimal("0.160"), 3)));

    @Override
    protected SpeciesGrowthProfile profile() {
        return PROFILE;
    }

    @Override
    public boolean supports(DemandForecastInput input) {
        if (input.consumerType() != ConsumerType.POULTRY) return false;
        if (input.species() == null) return false;
        if (!"CHICKEN".equalsIgnoreCase(input.species())) return false;
        return input.productionType() == null
                || "MEAT".equalsIgnoreCase(input.productionType())
                || "GROWER".equalsIgnoreCase(input.productionType());
    }

    @Override
    public String strategyName() {
        return "ChickenMeat";
    }
}