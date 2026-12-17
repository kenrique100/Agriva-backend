package com.agriva.farming.ai;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "agriva.crops.ai")
public class CropAiProperties {
    private boolean enabled = false;
    private String provider = "gemini";
    private String model = "gemini-3.5-flash-lite";
    private String apiKey = "";
    private int timeoutSeconds = 30;
    private int maxAttempts = 3;
    private int maxOutputTokens = 800;
}