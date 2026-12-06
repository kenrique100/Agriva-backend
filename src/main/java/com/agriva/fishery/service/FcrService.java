package com.agriva.fishery.service;

import com.agriva.fishery.model.dto.response.PondFcrResponse;

import java.time.LocalDate;
import java.util.UUID;

public interface FcrService {

    PondFcrResponse compute(UUID pondId, UUID farmId, LocalDate from, LocalDate to);
}