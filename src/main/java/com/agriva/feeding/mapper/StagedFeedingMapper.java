package com.agriva.feeding.mapper;

import com.agriva.feeding.model.dto.response.StagedFeedingEventResponse;
import com.agriva.feeding.model.dto.response.StagedFeedingFormulationResponse;
import com.agriva.feeding.model.dto.response.StagedFeedingIngredientResponse;
import com.agriva.feeding.model.dto.response.StagedFeedingProductionResponse;
import com.agriva.feeding.model.entity.StagedFeedingEvent;
import com.agriva.feeding.model.entity.StagedFeedingFormulation;
import com.agriva.feeding.model.entity.StagedFeedingIngredient;
import com.agriva.feeding.model.entity.StagedFeedingProduction;
import org.springframework.stereotype.Component;

@Component
public class StagedFeedingMapper {

    public StagedFeedingIngredientResponse toResponse(StagedFeedingIngredient s) {
        return new StagedFeedingIngredientResponse(
                s.getId(), s.getFarmId(), s.getStatus().name(), s.getValidationErrors(),
                s.getPayloadJson(), s.getSubmittedByUserId(), s.getSubmittedByEmail(),
                s.getSubmittedAt(), s.getLastAttemptAt(), s.getNextRetryAt(),
                s.getProcessedAt(), s.getMovedIngredientId(), s.getRetryCount());
    }

    public StagedFeedingFormulationResponse toResponse(StagedFeedingFormulation s) {
        return new StagedFeedingFormulationResponse(
                s.getId(), s.getFarmId(), s.getStatus().name(), s.getValidationErrors(),
                s.getPayloadJson(), s.getSubmittedByUserId(), s.getSubmittedByEmail(),
                s.getSubmittedAt(), s.getLastAttemptAt(), s.getNextRetryAt(),
                s.getProcessedAt(), s.getMovedFormulationId(), s.getRetryCount());
    }

    public StagedFeedingProductionResponse toResponse(StagedFeedingProduction s) {
        return new StagedFeedingProductionResponse(
                s.getId(), s.getFarmId(), s.getStatus().name(), s.getValidationErrors(),
                s.getPayloadJson(), s.getSubmittedByUserId(), s.getSubmittedByEmail(),
                s.getSubmittedAt(), s.getLastAttemptAt(), s.getNextRetryAt(),
                s.getProcessedAt(), s.getMovedBatchId(), s.getRetryCount());
    }

    public StagedFeedingEventResponse toResponse(StagedFeedingEvent s) {
        return new StagedFeedingEventResponse(
                s.getId(), s.getFarmId(), s.getStatus().name(), s.getValidationErrors(),
                s.getPayloadJson(), s.getSubmittedByUserId(), s.getSubmittedByEmail(),
                s.getSubmittedAt(), s.getLastAttemptAt(), s.getNextRetryAt(),
                s.getProcessedAt(), s.getMovedFeedingId(), s.getRetryCount());
    }
}