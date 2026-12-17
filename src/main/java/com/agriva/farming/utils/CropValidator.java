package com.agriva.farming.utils;

import com.agriva.farming.model.dto.requests.CropCycleRequest;
import com.agriva.farming.model.dto.requests.CropRequest;
import com.agriva.farming.model.entity.Crop;
import com.agriva.farming.repository.CropRepository;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class CropValidator {

    private final CropRepository cropRepository;

    public Crop load(UUID id, UUID farmId) {
        return cropRepository.findByIdAndFarmId(id, farmId)
                .orElseThrow(() -> new ResourceNotFoundException("Crop not found"));
    }

    public void validateCreation(CropCycleRequest req) {
        if (req.getPlantingDate() == null) {
            throw new BusinessException("Planting date is required");
        }
        if (req.getNotes() != null && req.getNotes().length() > 2000) {
            throw new BusinessException("Notes must not exceed 2000 characters");
        }
        if (req.getExpectedHarvestDate() != null
                && req.getExpectedHarvestDate().isBefore(req.getPlantingDate())) {
            throw new BusinessException("Expected harvest date cannot be before planting date");
        }
    }

    public void validateCreate(CropRequest req) {
        validateDays(req.getExpectedDaysToHarvest());
    }

    public void validateUpdate(CropRequest req) {
        validateDays(req.getExpectedDaysToHarvest());
    }

    private static void validateDays(Integer days) {
        if (days != null && (days <= 0 || days > 3650)) {
            throw new BusinessException("Expected days to harvest must be between 1 and 3650");
        }
    }
}