package com.agriva.feeding.ai;

import com.agriva.feeding.model.entity.FeedFormulationForecast;
import com.agriva.feeding.model.enums.AiForecastStatus;
import com.agriva.feeding.repository.FeedFormulationForecastRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "agriva.feeding.ai.enabled", havingValue = "true", matchIfMissing = true)
public class AiForecastPendingRecoveryJob {

    private final FeedFormulationForecastRepository forecastRepo;
    private final AiForecastRequestConsumer consumer;

    @Scheduled(fixedDelayString = "${agriva.feeding.ai.recovery-interval-ms:15000}")
    public void recoverStuckForecasts() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime pendingCutoff = now.minusSeconds(60);
        LocalDateTime processingCutoff = now.minusMinutes(10);

        List<FeedFormulationForecast> stuck = forecastRepo.findStuckForecasts(
                AiForecastStatus.PENDING,
                AiForecastStatus.PROCESSING,
                pendingCutoff,
                processingCutoff);

        if (stuck.isEmpty()) return;

        log.warn("AI forecast recovery: {} stuck forecast(s) found — re-driving", stuck.size());
        for (FeedFormulationForecast f : stuck) {
            try {
                consumer.onRequest(new FeedAiRequestEvent(
                        f.getId(), f.getFarmId(), f.getCreatedByUserId(), now), 0, 0L);
            } catch (Exception e) {
                log.error("Recovery failed for AI forecast {}: {}", f.getId(), e.getMessage(), e);
            }
        }
    }
}