package com.agriva.feeding.calculator;

import java.math.BigDecimal;

public record MonthlyFeedProjection(
        int monthNumber,
        BigDecimal feedKg
) {}