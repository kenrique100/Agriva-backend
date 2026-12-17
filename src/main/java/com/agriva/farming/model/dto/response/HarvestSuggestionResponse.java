package com.agriva.farming.model.dto.response;

import java.time.LocalDate;

public record HarvestSuggestionResponse(
        LocalDate suggestedHarvestDate,
        int suggestedDaysToHarvest,
        String confidence,
        String rationale,
        String provider,
        String model) {}