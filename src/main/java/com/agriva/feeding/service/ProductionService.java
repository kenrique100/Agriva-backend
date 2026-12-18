package com.agriva.feeding.service;

import com.agriva.feeding.model.dto.request.ProduceFeedFromAiForecastRequest;
import com.agriva.feeding.model.dto.request.ProduceFeedFromForecastRequest;
import com.agriva.feeding.model.dto.request.ProductionRequest;
import com.agriva.feeding.model.dto.response.FarmStoreResponse;
import com.agriva.feeding.model.dto.response.FeedBatchResponse;
import com.agriva.feeding.model.dto.response.ProduceFeedFromAiForecastResponse;
import com.agriva.feeding.model.dto.response.ProduceFeedFromForecastResponse;
import com.agriva.feeding.model.entity.FeedFormulationForecast;
import com.agriva.feeding.model.entity.FeedFormulationForecastLine;
import com.agriva.shared.models.enums.Currency;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface ProductionService {

    FeedBatchResponse produce(ProductionRequest req, UUID farmId, UUID userId);

    Page<FeedBatchResponse> listBatches(UUID farmId, Pageable pageable, Currency displayCurrency);

    FarmStoreResponse getStore(UUID farmId);

    ProduceFeedFromForecastResponse produceFromForecast(UUID forecastId,
                                                        ProduceFeedFromForecastRequest request,
                                                        UUID farmId, UUID userId,
                                                        String idempotencyKey);

    ProduceFeedFromForecastResponse replayByKey(UUID farmId, String idempotencyKey);

    ProduceFeedFromAiForecastResponse produceFromAiForecast(FeedFormulationForecast forecast,
                                                            List<FeedFormulationForecastLine> aiLines,
                                                            ProduceFeedFromAiForecastRequest request,
                                                            UUID farmId, UUID userId,
                                                            String idempotencyKey);

    default Page<FeedBatchResponse> listBatches(UUID farmId, Pageable pageable) {
        return listBatches(farmId, pageable, null);
    }
}