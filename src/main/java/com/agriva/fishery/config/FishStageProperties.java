package com.agriva.fishery.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Configurable weight bands for {@link com.agriva.fishery.model.enums.FishStage}.
 * All values in grams. {@code adultMinG} doubles as {@code growerMaxG}; there
 * is no explicit adult upper bound because it is conceptually open-ended.
 */
@Data
@Component
@ConfigurationProperties(prefix = "agriva.fishery.stages")
public class FishStageProperties {

    private BigDecimal fryMaxG = new BigDecimal("5");
    private BigDecimal fingerlingMaxG = new BigDecimal("50");
    private BigDecimal juvenileMaxG = new BigDecimal("200");
    private BigDecimal growerMaxG = new BigDecimal("500");
}