package com.agriva.farming.services;

import com.agriva.farming.model.dto.requests.CropCycleRequest;
import com.agriva.farming.model.dto.response.CropCycleResponse;

import java.util.List;
import java.util.UUID;

public interface CropCycleService {

    List<CropCycleResponse> getCycles(UUID farmId);

    CropCycleResponse getCycle(UUID id, UUID farmId);

    CropCycleResponse createCycle(CropCycleRequest req, UUID farmId);

    CropCycleResponse updateCycleStatus(UUID id, String status, UUID farmId);

    void deleteCycle(UUID id, UUID farmId);
}