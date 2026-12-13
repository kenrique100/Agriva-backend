package com.agriva.feeding.calculator;

import com.agriva.feeding.port.ConsumerType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
public class ChickenEggDemandStrategy extends AbstractPoultryDemandStrategy {

    private static final SpeciesGrowthProfile PROFILE = new SpeciesGrowthProfile(
            "agriva-chicken-egg-v1",
            "Chicken layer (egg)",
            List.of(
                    new SpeciesGrowthProfile.Stage("PULLET_GROWER", 100,
                            new BigDecimal("0.040"), new BigDecimal("1.400"),
                            new BigDecimal("0.060"), 2),
                    new SpeciesGrowthProfile.Stage("LAYER", 365,
                            new BigDecimal("1.400"), new BigDecimal("1.850"),
                            new BigDecimal("0.110"), 2)));

    @Override
    protected SpeciesGrowthProfile profile() {
        return PROFILE;
    }

    @Override
    public boolean supports(DemandForecastInput input) {
        if (input.consumerType() != ConsumerType.POULTRY) return false;
        if (input.species() == null) return false;
        if (!"CHICKEN".equalsIgnoreCase(input.species())) return false;
        return "EGG".equalsIgnoreCase(input.productionType())
                || "BREEDER".equalsIgnoreCase(input.productionType())
                || "DUAL_PURPOSE".equalsIgnoreCase(input.productionType());
    }

    @Override
    public String strategyName() {
        return "ChickenEgg";
    }
}