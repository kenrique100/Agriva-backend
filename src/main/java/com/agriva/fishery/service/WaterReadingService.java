package com.agriva.fishery.service;

import com.agriva.fishery.model.dto.request.WaterReadingRequest;
import com.agriva.fishery.model.dto.response.WaterReadingResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.UUID;

public interface WaterReadingService {
    WaterReadingResponse record(UUID pondId, WaterReadingRequest request, UUID farmId, UUID userId);
    Page<WaterReadingResponse> list(UUID pondId, UUID farmId, LocalDateTime from, LocalDateTime to, Pageable pageable);
    WaterReadingResponse latest(UUID pondId, UUID farmId);
    void voidReading(UUID pondId, UUID readingId, String reason, UUID farmId, UUID userId);
}