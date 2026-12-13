package com.agriva.feeding.calculator;

public interface DemandForecastStrategy {

    boolean supports(DemandForecastInput input);

    DemandForecastResult calculate(DemandForecastInput input);

    String strategyName();
}