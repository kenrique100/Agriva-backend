package com.agriva.fishery.service;

import com.agriva.fishery.model.dto.response.FisherySummaryResponse;

import java.util.UUID;

public interface FisherySummaryService {
    FisherySummaryResponse summary(UUID farmId);
}