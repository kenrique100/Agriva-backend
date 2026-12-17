package com.agriva.feeding.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "agriva.feeding.ai")
public class FeedAiProperties {

    private boolean enabled = true;
    private String provider = "gemini";
    private String model = "gemini-3.5-flash-lite";
    private String apiKey = "";
    private long timeoutSeconds = 60;
    private int maxAttempts = 3;
    private int maxOutputTokens = 2500;
    private boolean requireStructuredOutput = true;
    private boolean validateResponse = true;
    private boolean requireHumanApproval = true;
    private boolean allowTemplateFallback = true;
    private int dailyRequestLimit = 3;
}