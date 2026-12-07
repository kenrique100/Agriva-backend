package com.agriva.fishery.service;

import com.agriva.fishery.model.dto.request.WaterTreatmentRequest;
import com.agriva.fishery.model.dto.response.WaterTreatmentResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface WaterTreatmentService {
    WaterTreatmentResponse record(UUID pondId, WaterTreatmentRequest request, UUID farmId, UUID userId);
    Page<WaterTreatmentResponse> list(UUID pondId, UUID farmId, Pageable pageable);
    WaterTreatmentResponse voidTreatment(UUID pondId, UUID id, String reason, UUID farmId, UUID userId);
}