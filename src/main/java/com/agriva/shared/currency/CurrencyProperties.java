package com.agriva.shared.currency;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "agriva.currency")
public class CurrencyProperties {

    private Provider provider = new Provider();
    private Cache cache = new Cache();
    private Http http = new Http();

    @Getter
    @Setter
    public static class Provider {
        private String baseUrl = "https://api.exchangerate.host";
        private String latestPath = "/latest";
        private String apiKey = "";
        private String apiKeyParam = "access_key";
        private String name = "exchangerate.host";
    }

    @Getter
    @Setter
    public static class Cache {
        private long ttlSeconds = 300;
    }

    @Getter
    @Setter
    public static class Http {
        private int connectTimeoutMs = 3000;
        private int readTimeoutMs = 5000;
    }
}