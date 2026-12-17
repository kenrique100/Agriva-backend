package com.agriva.farming.ai;

import com.agriva.farming.model.entity.Crop;
import com.agriva.farming.repository.CropRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class CropAiService {

    private static final int FALLBACK_DAYS_DEFAULT = 90;

    private final CropAiProperties properties;
    private final Optional<CropAiProvider> provider;
    private final CropRepository cropRepo;

    public CropAiProvider.DaysToHarvestSuggestion suggestDaysToHarvest(
            String cropName, String variety, UUID cropId, UUID farmId) {

        if (properties.isEnabled() && provider.isPresent()) {
            try {
                return provider.get().suggestDaysToHarvest(cropName, variety);
            } catch (Exception e) {
                log.warn("Crop AI days-to-harvest failed for {}/{}: {}",
                        cropName, variety, e.getMessage());
            }
        }
        return fallbackDays(cropName, variety, cropId, farmId);
    }

    public CropAiProvider.HarvestSuggestion suggestHarvestDate(
            String cropName, String variety, LocalDate plantingDate,
            String soilType, UUID cropId, UUID farmId) {

        if (properties.isEnabled() && provider.isPresent()) {
            try {
                return provider.get().suggestHarvestDate(cropName, variety, plantingDate, soilType);
            } catch (Exception e) {
                log.warn("Crop AI harvest-date failed for {}/{}: {}",
                        cropName, variety, e.getMessage());
            }
        }
        return fallbackHarvest(cropName, variety, plantingDate, cropId, farmId);
    }

    private CropAiProvider.DaysToHarvestSuggestion fallbackDays(
            String cropName, String variety, UUID cropId, UUID farmId) {
        int days = resolveFallbackDays(cropId, farmId);
        return new CropAiProvider.DaysToHarvestSuggestion(
                days, "LOW",
                "Fallback estimate: " + days + " days. Configure AI for a tailored suggestion.",
                "fallback", "static");
    }

    private CropAiProvider.HarvestSuggestion fallbackHarvest(
            String cropName, String variety, LocalDate plantingDate,
            UUID cropId, UUID farmId) {
        int days = resolveFallbackDays(cropId, farmId);
        LocalDate harvest = plantingDate != null ? plantingDate.plusDays(days) : null;
        return new CropAiProvider.HarvestSuggestion(
                harvest, days, "LOW",
                "Fallback estimate: " + days + " days from planting. Configure AI for a tailored suggestion.",
                "fallback", "static");
    }

    private int resolveFallbackDays(UUID cropId, UUID farmId) {
        if (cropId != null && farmId != null) {
            Crop crop = cropRepo.findByIdAndFarmId(cropId, farmId).orElse(null);
            if (crop != null && crop.getExpectedDaysToHarvest() != null) {
                return crop.getExpectedDaysToHarvest();
            }
        }
        return FALLBACK_DAYS_DEFAULT;
    }
}