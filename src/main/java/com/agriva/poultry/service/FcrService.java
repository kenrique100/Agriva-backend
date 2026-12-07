package com.agriva.poultry.service;

import com.agriva.poultry.model.dto.response.BatchFcrResponse;

import java.util.UUID;

public interface FcrService {

    BatchFcrResponse compute(UUID batchId, UUID farmId);
}