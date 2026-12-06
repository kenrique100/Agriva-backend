package com.agriva.fishery.service;

import com.agriva.fishery.model.dto.response.FisheryEconomicsResponse;

import java.time.LocalDate;
import java.util.UUID;

public interface FisheryEconomicsService {

    FisheryEconomicsResponse compute(UUID pondId, UUID farmId,
                                     LocalDate from, LocalDate to);
}