package com.agriva.farming.utils;

import com.agriva.farming.model.dto.requests.CropCycleRequest;
import com.agriva.farming.model.entity.Crop;
import com.agriva.farming.model.entity.CropCycle;
import com.agriva.farming.model.entity.Field;
import com.agriva.farming.model.enums.CropCycleStatus;
import com.agriva.farming.repository.CropCycleRepository;
import com.agriva.farming.repository.CropRepository;
import com.agriva.farming.repository.FieldRepository;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class CropCycleValidator {

    private final CropCycleRepository cycleRepository;
    private final FieldRepository fieldRepository;
    private final CropRepository cropRepository;

    public Field loadField(UUID fieldId, UUID farmId) {
        return fieldRepository.findByIdAndFarmId(fieldId, farmId)
                .orElseThrow(() -> new ResourceNotFoundException("Field not found"));
    }

    public Crop loadCrop(UUID cropId, UUID farmId) {
        return cropRepository.findByIdAndFarmId(cropId, farmId)
                .orElseThrow(() -> new ResourceNotFoundException("Crop not found"));
    }

    public CropCycle load(UUID id, UUID farmId) {
        return cycleRepository.findByIdAndFarmIdLive(id, farmId)
                .orElseThrow(() -> new ResourceNotFoundException("Crop cycle not found"));
    }

    public void validateCreation(CropCycleRequest req) {
        if (req.getPlantingDate() == null) {
            throw new BusinessException("Planting date is required");
        }
        if (req.getNotes() != null && req.getNotes().length() > 2000) {
            throw new BusinessException("Notes must not exceed 2000 characters");
        }
    }

    public void validateTransition(CropCycleStatus from, CropCycleStatus to) {
        CropCycleRules.requireAllowed(from, to);
    }

    public void validateFieldHasNoCycles(UUID fieldId) {
        if (cycleRepository.existsByFieldId(fieldId)) {
            throw new BusinessException(
                    "Cannot delete field with crop cycle history. Archive it instead.");
        }
    }

    public void validateCropHasNoCycles(UUID cropId) {
        if (cycleRepository.existsByCropId(cropId)) {
            throw new BusinessException(
                    "Cannot delete crop with crop cycle history. Archive it instead.");
        }
    }
}