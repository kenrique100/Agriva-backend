package com.agriva.finance.service;

import java.math.BigDecimal;

public record InvestmentGuardResult(Status status, BigDecimal remaining) {
    public enum Status { SUCCESS, NO_ACTIVE_INVESTMENT, LIMIT_EXCEEDED }
}