package com.agriva.fishery.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "agriva.fishery")
public class FisheryProperties {

    private boolean enabled = true;
    private boolean mortalityEnabled = true;
    private boolean treatmentsEnabled = true;
    private boolean growthSamplesEnabled = true;
}