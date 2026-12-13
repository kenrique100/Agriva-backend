package com.agriva.farming.config;

import com.agriva.farming.port.LinkedRecordLookupPort;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FarmingPortConfig {

    @Bean
    @ConditionalOnMissingBean(LinkedRecordLookupPort.class)
    public LinkedRecordLookupPort defaultLinkedRecordLookupPort() {
        return new LinkedRecordLookupPort() {};
    }
}