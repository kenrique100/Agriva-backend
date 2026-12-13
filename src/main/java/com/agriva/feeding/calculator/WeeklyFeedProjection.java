package com.agriva.feeding.calculator;

import java.math.BigDecimal;

public record WeeklyFeedProjection(
        int weekNumber,
        BigDecimal feedKg,
        int feedingCount
) {}