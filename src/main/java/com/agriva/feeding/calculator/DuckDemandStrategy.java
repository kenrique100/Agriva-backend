package com.agriva.feeding.calculator;

import com.agriva.feeding.port.ConsumerType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
public class DuckDemandStrategy extends AbstractPoultryDemandStrategy {

    private static final SpeciesGrowthProfile PROFILE = new SpeciesGrowthProfile(
            "agriva-duck-v1",
            "Duck grow-out",
            List.of(
                    new SpeciesGrowthProfile.Stage("STARTER", 14,
                            new BigDecimal("0.050"), new BigDecimal("0.500"),
                            new BigDecimal("0.040"), 4),
                    new SpeciesGrowthProfile.Stage("GROWER", 28,
                            new BigDecimal("0.500"), new BigDecimal("2.000"),
                            new BigDecimal("0.150"), 3),
                    new SpeciesGrowthProfile.Stage("FINISHER", 14,
                            new BigDecimal("2.000"), new BigDecimal("3.200"),
                            new BigDecimal("0.250"), 3)));

    @Override
    protected SpeciesGrowthProfile profile() {
        return PROFILE;
    }

    @Override
    public boolean supports(DemandForecastInput input) {
        return input.consumerType() == ConsumerType.POULTRY
                && "DUCK".equalsIgnoreCase(input.species());
    }

    @Override
    public String strategyName() {
        return "Duck";
    }
}