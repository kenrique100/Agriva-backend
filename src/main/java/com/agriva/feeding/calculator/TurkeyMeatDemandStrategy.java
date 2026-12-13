package com.agriva.feeding.calculator;

import com.agriva.feeding.port.ConsumerType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
public class TurkeyMeatDemandStrategy extends AbstractPoultryDemandStrategy {

    private static final SpeciesGrowthProfile PROFILE = new SpeciesGrowthProfile(
            "agriva-turkey-meat-v1",
            "Turkey grow-out (meat)",
            List.of(
                    new SpeciesGrowthProfile.Stage("STARTER", 21,
                            new BigDecimal("0.060"), new BigDecimal("0.800"),
                            new BigDecimal("0.050"), 4),
                    new SpeciesGrowthProfile.Stage("GROWER", 42,
                            new BigDecimal("0.800"), new BigDecimal("4.500"),
                            new BigDecimal("0.220"), 3),
                    new SpeciesGrowthProfile.Stage("FINISHER", 21,
                            new BigDecimal("4.500"), new BigDecimal("10.000"),
                            new BigDecimal("0.400"), 3)));

    @Override
    protected SpeciesGrowthProfile profile() {
        return PROFILE;
    }

    @Override
    public boolean supports(DemandForecastInput input) {
        return input.consumerType() == ConsumerType.POULTRY
                && "TURKEY".equalsIgnoreCase(input.species());
    }

    @Override
    public String strategyName() {
        return "TurkeyMeat";
    }
}