package com.agriva.finance.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "agriva.finance")
public class FinanceProperties {
    private InvestmentMode investmentMode = InvestmentMode.RECORD_ANYWAY;

    public enum InvestmentMode {
        RECORD_ANYWAY, STRICT
    }
}