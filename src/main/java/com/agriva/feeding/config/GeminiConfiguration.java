package com.agriva.feeding.config;

import com.google.genai.Client;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class GeminiConfiguration {

    @Bean
    @ConditionalOnProperty(name = "agriva.feeding.ai.enabled", havingValue = "true")
    public Client geminiClient(FeedAiProperties properties) {
        return Client.builder()
                .apiKey(properties.getApiKey())
                .build();
    }
}