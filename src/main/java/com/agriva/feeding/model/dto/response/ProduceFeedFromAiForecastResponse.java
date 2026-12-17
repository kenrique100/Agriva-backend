package com.agriva.feeding.model.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProduceFeedFromAiForecastResponse {
    private FormulationResponse formulation;
    private FeedBatchResponse feedBatch;
    private boolean replayed;
}