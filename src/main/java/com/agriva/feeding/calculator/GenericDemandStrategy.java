package com.agriva.feeding.calculator;

import com.agriva.feeding.port.ConsumerType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class GenericDemandStrategy implements DemandForecastStrategy {

    private final FeedDemandForecaster delegate;

    @Override
    public boolean supports(DemandForecastInput input) {
        return input.consumerType() == ConsumerType.LIVESTOCK
                || input.consumerType() == ConsumerType.OTHER
                || input.consumerType() == null;
    }

    @Override
    public DemandForecastResult calculate(DemandForecastInput input) {
        return delegate.calculate(input);
    }

    @Override
    public String strategyName() {
        return "Generic";
    }
}