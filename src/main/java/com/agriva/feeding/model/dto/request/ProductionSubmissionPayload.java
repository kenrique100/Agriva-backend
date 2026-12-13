package com.agriva.feeding.model.dto.request;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record ProductionSubmissionPayload(
        String formulationName,
        BigDecimal producedKg,
        LocalDate productionDate,
        String notes,
        UUID forecastId
) {}