package com.agriva.feeding;

import com.agriva.feeding.mapper.DemandForecastMapper;
import com.agriva.feeding.model.dto.response.DemandForecastResponse;
import com.agriva.feeding.model.entity.DemandForecast;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DemandForecastMapperHouseIdTest {

    private final DemandForecastMapper mapper = new DemandForecastMapper(new ObjectMapper());

    @Test
    void houseIdMapsToResponse() {
        UUID houseId = UUID.randomUUID();
        UUID farmId = UUID.randomUUID();
        DemandForecast forecast = DemandForecast.builder()
                .id(UUID.randomUUID())
                .farmId(farmId)
                .houseId(houseId)
                .species("CHICKEN")
                .numberOfHead(300L)
                .initialWeightKg(new BigDecimal("0.5"))
                .targetWeightKg(new BigDecimal("2.0"))
                .totalFeedKg(new BigDecimal("100"))
                .totalDays(30)
                .averageDailyFeedKg(new BigDecimal("3.33"))
                .algorithmVersion("test-v1")
                .build();

        DemandForecastResponse resp = mapper.toResponse(forecast, List.of());

        assertThat(resp.getHouseId()).isEqualTo(houseId);
    }

    @Test
    void nullHouseIdMapsToNull() {
        DemandForecast forecast = DemandForecast.builder()
                .id(UUID.randomUUID())
                .farmId(UUID.randomUUID())
                .species("TILAPIA")
                .numberOfHead(100L)
                .initialWeightKg(new BigDecimal("0.01"))
                .targetWeightKg(new BigDecimal("0.5"))
                .totalFeedKg(new BigDecimal("50"))
                .totalDays(20)
                .averageDailyFeedKg(new BigDecimal("2.5"))
                .algorithmVersion("test-v1")
                .build();

        DemandForecastResponse resp = mapper.toResponse(forecast, List.of());

        assertThat(resp.getHouseId()).isNull();
    }
}