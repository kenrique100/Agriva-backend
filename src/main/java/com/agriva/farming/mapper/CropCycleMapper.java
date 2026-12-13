package com.agriva.farming.mapper;

import com.agriva.farming.model.dto.response.CropCycleResponse;
import com.agriva.farming.model.dto.response.StagedCropCycleResponse;
import com.agriva.farming.model.entity.CropCycle;
import com.agriva.farming.model.entity.StagedCropCycle;
import org.springframework.stereotype.Component;

@Component
public class CropCycleMapper {

    public CropCycleResponse toResponse(CropCycle cc) {
        return new CropCycleResponse(
                cc.getId(), cc.getField().getId(), cc.getField().getName(),
                cc.getCrop().getId(), cc.getCrop().getName(),
                cc.getPlantingDate(), cc.getExpectedHarvestDate(), cc.getActualHarvestDate(),
                cc.getStatus().name(), cc.getNotes()
        );
    }

    public StagedCropCycleResponse toStaging(StagedCropCycle s) {
        return new StagedCropCycleResponse(
                s.getId(), s.getFarmId(), s.getStatus().name(),
                s.getValidationErrors(), s.getPayloadJson(),
                s.getSubmittedByUserId(), s.getSubmittedByEmail(),
                s.getSubmittedAt(), s.getLastAttemptAt(), s.getNextRetryAt(),
                s.getProcessedAt(), s.getMovedCycleId(), s.getRetryCount());
    }
}