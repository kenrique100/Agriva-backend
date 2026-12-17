package com.agriva.farming.ai;

import java.time.LocalDate;

public interface CropAiProvider {
    DaysToHarvestSuggestion suggestDaysToHarvest(String cropName, String variety);
    HarvestSuggestion suggestHarvestDate(String cropName, String variety,
                                         LocalDate plantingDate, String soilType);
    String providerName();
    String modelName();

    record DaysToHarvestSuggestion(int suggestedDaysToHarvest, String confidence,
                                   String rationale, String provider, String model) {}

    record HarvestSuggestion(LocalDate suggestedHarvestDate, int suggestedDaysToHarvest,
                             String confidence, String rationale,
                             String provider, String model) {}
}