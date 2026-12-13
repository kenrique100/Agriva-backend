package com.agriva.feeding.calculator;

import com.agriva.shared.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
public class DemandForecastStrategyRegistry {

    private final List<DemandForecastStrategy> strategies;

    public DemandForecastStrategyRegistry(List<DemandForecastStrategy> strategies) {
        this.strategies = strategies;
    }

    public DemandForecastResult calculate(DemandForecastInput input) {
        DemandForecastStrategy chosen = strategies.stream()
                .filter(s -> s.supports(input))
                .findFirst()
                .orElseThrow(() -> new BusinessException(
                        "No demand forecast strategy for consumerType="
                                + input.consumerType() + ", species="
                                + input.species() + ", productionType="
                                + input.productionType()));
        log.debug("Demand forecast using strategy '{}' for species={} type={}",
                chosen.strategyName(), input.species(), input.productionType());
        return chosen.calculate(input);
    }
}