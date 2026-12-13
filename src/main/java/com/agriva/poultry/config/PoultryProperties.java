package com.agriva.poultry.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "agriva.poultry")
public class PoultryProperties {

    private boolean enabled = true;
    private boolean healthEnabled = false;
}