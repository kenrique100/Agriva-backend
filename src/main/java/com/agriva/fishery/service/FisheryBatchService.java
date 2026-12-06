package com.agriva.fishery.service;

import com.agriva.fishery.model.dto.response.FisheryBatchResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.UUID;

public interface FisheryBatchService {

    void createBatch(UUID farmId, UUID pondId, String species,
                     long headCount, LocalDate startDate);

    void decrementFifo(UUID farmId, UUID pondId, String species, long quantity);

    Page<FisheryBatchResponse> listForPond(UUID farmId, UUID pondId, Pageable pageable);
}