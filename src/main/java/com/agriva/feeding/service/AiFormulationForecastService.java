package com.agriva.feeding.service;

import com.agriva.feeding.model.dto.request.AiFormulationForecastRequest;
import com.agriva.feeding.model.dto.response.AiFormulationForecastResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface AiFormulationForecastService {

    AiFormulationForecastResponse requestForecast(
            AiFormulationForecastRequest request, UUID farmId, UUID userId);

    AiFormulationForecastResponse get(UUID id, UUID farmId);

    Page<AiFormulationForecastResponse> list(UUID farmId, Pageable pageable);

    AiFormulationForecastResponse approve(UUID id, UUID farmId, UUID userId);

    AiFormulationForecastResponse reject(UUID id, UUID farmId, UUID userId, String reason);

    AiFormulationForecastResponse retry(UUID id, UUID farmId, UUID userId);
}