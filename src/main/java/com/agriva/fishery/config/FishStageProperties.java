package com.agriva.fishery.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Data
@Component
@ConfigurationProperties(prefix = "agriva.fishery.stages")
public class FishStageProperties {

    private BigDecimal fryMaxG = new BigDecimal("5");
    private BigDecimal fingerlingMaxG = new BigDecimal("50");
    private BigDecimal juvenileMaxG = new BigDecimal("200");
    private BigDecimal growerMaxG = new BigDecimal("500");
}