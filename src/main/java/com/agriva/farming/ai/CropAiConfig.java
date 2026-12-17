package com.agriva.farming.ai;

import com.google.genai.Client;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(CropAiProperties.class)
public class CropAiConfig {

    @Bean("cropGeminiClient")
    @ConditionalOnProperty(name = "agriva.crops.ai.enabled", havingValue = "true")
    public Client cropGeminiClient(CropAiProperties props) {
        if (props.getApiKey() == null || props.getApiKey().isBlank()) {
            throw new IllegalStateException(
                    "agriva.crops.ai.enabled=true but no API key configured. "
                            + "Set GOOGLE_API_KEY or agriva.crops.ai.api-key.");
        }
        return Client.builder().apiKey(props.getApiKey()).build();
    }
}