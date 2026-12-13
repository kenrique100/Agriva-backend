package com.agriva.feeding;

import com.agriva.feeding.ai.FeedAiProvider;
import com.agriva.feeding.ai.FeedAiRequestEvent;
import com.agriva.feeding.ai.FeedAiRequestPublisher;
import com.agriva.feeding.model.dto.request.AiFormulationForecastRequest;
import com.agriva.feeding.model.dto.response.AiFormulationForecastResponse;
import com.agriva.feeding.model.entity.FeedFormulationForecast;
import com.agriva.feeding.model.enums.AiForecastStatus;
import com.agriva.feeding.port.ConsumerType;
import com.agriva.feeding.repository.FeedFormulationForecastRepository;
import com.agriva.feeding.service.AiFormulationForecastService;
import com.agriva.shared.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@TestPropertySource(properties = {
        "agriva.feeding.ai.enabled=true",
        "agriva.feeding.ai.api-key=test-dummy-key"
})
class AiFormulationForecastAsyncIT {

    @Autowired private AiFormulationForecastService service;
    @Autowired private FeedFormulationForecastRepository forecastRepo;

    @MockitoBean private FeedAiProvider provider;
    @MockitoBean private FeedAiRequestPublisher publisher;

    private AiFormulationForecastRequest buildRequest() {
        AiFormulationForecastRequest req = new AiFormulationForecastRequest();
        req.setConsumerType(ConsumerType.POULTRY);
        req.setSpecies("CHICKEN");
        req.setProductionType("MEAT");
        req.setGrowthStage("STARTER");
        req.setTargetQuantityKg(new BigDecimal("100"));
        return req;
    }

    @Test
    void requestPersistsPendingStatusAndPublishesEvent() {
        when(provider.providerName()).thenReturn("gemini");
        when(provider.modelName()).thenReturn("gemini-test-model");
        doNothing().when(publisher).publish(any(FeedAiRequestEvent.class));

        UUID farmId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        AiFormulationForecastResponse resp =
                service.requestForecast(buildRequest(), farmId, userId);

        assertThat(resp.getId()).isNotNull();
        assertThat(resp.getStatus()).isEqualTo(AiForecastStatus.PENDING.name());
        assertThat(resp.getProvider()).isEqualTo("gemini");
        assertThat(resp.getModel()).isEqualTo("gemini-test-model");

        verify(publisher, times(1)).publish(any(FeedAiRequestEvent.class));

        FeedFormulationForecast saved =
                forecastRepo.findById(resp.getId()).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(AiForecastStatus.PENDING);
        assertThat(saved.getRequestSnapshot()).isNotNull();
        assertThat(saved.getRequestSnapshot()).contains("\"species\":\"CHICKEN\"");
        assertThat(saved.getRetryCount()).isZero();
        assertThat(saved.getGeneratedAt()).isNull();
    }

    @Test
    void retryOnNonFailedForecastThrows() {
        when(provider.providerName()).thenReturn("gemini");
        when(provider.modelName()).thenReturn("gemini-test-model");
        doNothing().when(publisher).publish(any(FeedAiRequestEvent.class));

        UUID farmId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        AiFormulationForecastResponse resp =
                service.requestForecast(buildRequest(), farmId, userId);

        assertThatThrownBy(() -> service.retry(resp.getId(), farmId, userId))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Only FAILED forecasts can be retried");
    }
}