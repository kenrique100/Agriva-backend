package com.agriva.farming.utils;

import com.agriva.farming.model.dto.requests.FieldRequest;
import com.agriva.farming.model.entity.Field;
import com.agriva.farming.repository.FieldRepository;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class FieldValidator {

    private final FieldRepository fieldRepository;

    public void validateCreate(FieldRequest req, UUID farmId) {
        validateSize(req.getSizeHectares());
        if (fieldRepository.existsByFarmIdAndName(farmId, req.getName())) {
            throw new BusinessException("Field with this name already exists");
        }
    }

    public void validateUpdate(Field current, FieldRequest req, UUID farmId) {
        validateSize(req.getSizeHectares());
        if (!current.getName().equals(req.getName())
                && fieldRepository.existsByFarmIdAndName(farmId, req.getName())) {
            throw new BusinessException("Field with this name already exists");
        }
    }

    public Field load(UUID id, UUID farmId) {
        return fieldRepository.findByIdAndFarmId(id, farmId)
                .orElseThrow(() -> new ResourceNotFoundException("Field not found"));
    }

    private static void validateSize(BigDecimal sizeHectares) {
        if (sizeHectares != null && sizeHectares.signum() < 0) {
            throw new BusinessException("Field size must be positive");
        }
    }
}