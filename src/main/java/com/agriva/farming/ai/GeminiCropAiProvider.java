package com.agriva.farming.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.genai.Client;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.GenerateContentResponse;
import com.google.genai.types.Schema;
import com.google.genai.types.Type;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@ConditionalOnProperty(name = "agriva.crops.ai.enabled", havingValue = "true")
public class GeminiCropAiProvider implements CropAiProvider {

    private final Client geminiClient;
    private final CropAiProperties properties;
    private final ObjectMapper objectMapper;

    public GeminiCropAiProvider(@Qualifier("cropGeminiClient") Client geminiClient,
                                CropAiProperties properties,
                                ObjectMapper objectMapper) {
        this.geminiClient = geminiClient;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    public DaysToHarvestSuggestion suggestDaysToHarvest(String cropName, String variety) {
        String prompt = buildDaysPrompt(cropName, variety);
        JsonNode root = callGemini(prompt);

        int days = root.path("suggestedDaysToHarvest").asInt(0);
        String confidence = root.path("confidence").asText("LOW");
        String rationale = root.path("rationale").asText("");

        if (days <= 0) {
            throw new IllegalStateException(
                    "Gemini returned invalid daysToHarvest: " + days);
        }
        return new DaysToHarvestSuggestion(
                days, confidence, rationale, providerName(), modelName());
    }

    @Override
    public HarvestSuggestion suggestHarvestDate(String cropName, String variety,
                                                LocalDate plantingDate, String soilType) {
        String prompt = buildHarvestPrompt(cropName, variety, plantingDate, soilType);
        JsonNode root = callGemini(prompt);

        int days = root.path("suggestedDaysToHarvest").asInt(0);
        String confidence = root.path("confidence").asText("LOW");
        String rationale = root.path("rationale").asText("");

        if (days <= 0) {
            throw new IllegalStateException(
                    "Gemini returned invalid daysToHarvest: " + days);
        }
        LocalDate harvestDate = plantingDate.plusDays(days);
        return new HarvestSuggestion(
                harvestDate, days, confidence, rationale, providerName(), modelName());
    }

    private JsonNode callGemini(String prompt) {
        GenerateContentConfig config = GenerateContentConfig.builder()
                .responseMimeType("application/json")
                .responseSchema(buildSchema())
                .candidateCount(1)
                .maxOutputTokens(properties.getMaxOutputTokens())
                .build();

        GenerateContentResponse response = geminiClient.models.generateContent(
                properties.getModel(), prompt, config);

        String text = response.text();
        if (text == null || text.isBlank()) {
            throw new IllegalStateException("Gemini returned an empty response");
        }
        try {
            return objectMapper.readTree(text);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to parse Gemini response: " + e.getMessage(), e);
        }
    }

    private String buildDaysPrompt(String cropName, String variety) {
        return """
                You are an agronomy expert helping a farm management system.

                TASK: Suggest the typical number of days from planting to harvest for the
                following crop variety, assuming tropical / sub-Saharan African growing
                conditions and average management practices.

                CROP: %s
                VARIETY: %s

                Respond ONLY with the structured JSON:
                - suggestedDaysToHarvest: integer (days from planting to harvest)
                - confidence: HIGH | MEDIUM | LOW (your certainty for this crop + variety)
                - rationale: 1-2 concise sentences citing the typical range and any
                  conditions that could shift timing (altitude, rainfall, season).

                Do NOT invent exact yields or prices. Focus only on maturity timing.
                """.formatted(safe(cropName), safe(variety));
    }

    private String buildHarvestPrompt(String cropName, String variety,
                                      LocalDate plantingDate, String soilType) {
        return """
                You are an agronomy expert helping a farm management system.

                TASK: Estimate the expected harvest date for the crop below, assuming
                tropical / sub-Saharan African growing conditions and average management.

                CROP: %s
                VARIETY: %s
                PLANTING DATE: %s
                FIELD SOIL TYPE: %s

                Respond ONLY with the structured JSON:
                - suggestedDaysToHarvest: integer (days from planting to harvest)
                - confidence: HIGH | MEDIUM | LOW
                - rationale: 1-2 concise sentences citing typical maturity range and any
                  soil/season conditions that could shift timing.

                Do NOT invent exact yields or prices. Focus only on maturity timing.
                """.formatted(safe(cropName), safe(variety),
                plantingDate != null ? plantingDate.toString() : "unknown",
                soilType != null && !soilType.isBlank() ? soilType : "unknown");
    }

    private Schema buildSchema() {
        return Schema.builder()
                .type(Type.Known.OBJECT)
                .properties(Map.of(
                        "suggestedDaysToHarvest",
                        Schema.builder().type(Type.Known.INTEGER).build(),
                        "confidence",
                        Schema.builder().type(Type.Known.STRING).build(),
                        "rationale",
                        Schema.builder().type(Type.Known.STRING).build()))
                .required(List.of("suggestedDaysToHarvest", "confidence", "rationale"))
                .build();
    }

    private static String safe(String s) {
        return (s == null || s.isBlank()) ? "(unspecified)" : s;
    }

    @Override public String providerName() { return "gemini"; }
    @Override public String modelName() { return properties.getModel(); }
}