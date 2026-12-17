package com.agriva.feeding.config;

import com.google.genai.Client;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FeedAiConfig {

    @Bean
    @ConditionalOnProperty(name = "agriva.feeding.ai.enabled", havingValue = "true", matchIfMissing = true)
    @ConditionalOnExpression("!T(org.springframework.util.StringUtils).isEmpty('${agriva.feeding.ai.api-key:}')")
    public Client geminiClient(FeedAiProperties props) {
        return Client.builder().apiKey(props.getApiKey()).build();
    }
}