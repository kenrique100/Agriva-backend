package com.agriva.farming.model.dto.response;

public record DaysToHarvestSuggestionResponse(
        int suggestedDaysToHarvest,
        String confidence,
        String rationale,
        String provider,
        String model) {}