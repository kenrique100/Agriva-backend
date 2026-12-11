package com.agriva.finance.service;

import java.math.BigDecimal;
import java.util.UUID;

public record InvestmentGuardResult(Status status, BigDecimal remaining, UUID investmentId) {

    public enum Status { SUCCESS, NO_ACTIVE_INVESTMENT, LIMIT_EXCEEDED, CURRENCY_MISMATCH }
}