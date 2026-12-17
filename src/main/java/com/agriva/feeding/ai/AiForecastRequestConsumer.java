package com.agriva.feeding.ai;

import com.agriva.feeding.model.entity.FeedFormulationForecast;
import com.agriva.feeding.model.entity.FeedFormulationForecastLine;
import com.agriva.feeding.model.enums.AiForecastStatus;
import com.agriva.feeding.repository.FeedFormulationForecastLineRepository;
import com.agriva.feeding.repository.FeedFormulationForecastRepository;
import com.agriva.feeding.utils.FeedJsonSerializer;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "agriva.feeding.ai.enabled", havingValue = "true", matchIfMissing = true)
public class AiForecastRequestConsumer {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final FeedFormulationForecastRepository forecastRepo;
    private final FeedFormulationForecastLineRepository lineRepo;
    private final FeedAiOrchestrator orchestrator;
    private final FeedJsonSerializer jsonSerializer;
    private final ObjectMapper objectMapper;

    @SuppressWarnings("unused")
    @KafkaListener(
            topics = FeedAiRequestKafkaConfig.STAGING_TOPIC,
            groupId = FeedAiRequestKafkaConfig.STAGING_CONSUMER_GROUP,
            containerFactory = "feedAiRequestKafkaListenerContainerFactory")
    public void onRequest(
            @Payload FeedAiRequestEvent event,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET) long offset) {

        if (event == null) {
            log.error("AI forecast Kafka payload was null partition={}, offset={}", partition, offset);
            return;
        }
        if (event.forecastId() == null || event.farmId() == null) {
            log.warn("Skipping malformed AI request {} (partition={}, offset={})", event, partition, offset);
            return;
        }

        FeedFormulationForecast forecast = forecastRepo
                .findByIdAndFarmIdLive(event.forecastId(), event.farmId())
                .orElse(null);
        if (forecast == null) {
            log.warn("AI request for unknown forecast {} on farm {}", event.forecastId(), event.farmId());
            return;
        }

        if (isTerminal(forecast.getStatus())) {
            log.info("AI request for forecast {} skipped — terminal {}", forecast.getId(), forecast.getStatus());
            return;
        }

        forecast.setStatus(AiForecastStatus.PROCESSING);
        forecast = forecastRepo.save(forecast);

        FeedAiContext ctx;
        try {
            ctx = objectMapper.readValue(forecast.getRequestSnapshot(), FeedAiContext.class);
        } catch (Exception e) {
            markFailed(forecast, "Failed to deserialize AI context: " + e.getMessage());
            return;
        }

        try {
            FeedAiOrchestrator.FeedAiResult result = orchestrator.generate(ctx);

            Map<UUID, FeedAiContext.AvailableIngredientLine> availById =
                    ctx.availableIngredients().stream()
                            .collect(Collectors.toMap(
                                    FeedAiContext.AvailableIngredientLine::ingredientId,
                                    i -> i, (a, b) -> a));

            BigDecimal targetKg = forecast.getTargetQuantityKg() != null
                    ? forecast.getTargetQuantityKg()
                    : (ctx.targetQuantityKg() != null ? ctx.targetQuantityKg() : BigDecimal.ZERO);

            List<LinePlan> plans = new ArrayList<>();
            List<String> clampWarnings = new ArrayList<>();
            BigDecimal actualTotal = BigDecimal.ZERO;

            List<FeedAiProposal.IngredientLine> rawLines =
                    result.proposal().ingredientLines() == null
                            ? List.of() : result.proposal().ingredientLines();

            for (FeedAiProposal.IngredientLine line : rawLines) {
                UUID ingredientId;
                try {
                    ingredientId = UUID.fromString(line.ingredientId());
                } catch (Exception e) {
                    continue;
                }
                FeedAiContext.AvailableIngredientLine ing = availById.get(ingredientId);
                if (ing == null) continue;

                BigDecimal pct = line.inclusionPercent() == null ? BigDecimal.ZERO : line.inclusionPercent();
                BigDecimal desired = targetKg.multiply(pct).divide(HUNDRED, 4, RoundingMode.HALF_UP);
                BigDecimal stock = ing.quantityOnHand() == null ? BigDecimal.ZERO : ing.quantityOnHand();
                BigDecimal capped = desired.min(stock);
                if (capped.compareTo(desired) < 0) {
                    clampWarnings.add("Ingredient '" + ing.name() + "' limited by stock: wanted "
                            + desired.setScale(2, RoundingMode.HALF_UP).toPlainString()
                            + " kg, available " + stock.stripTrailingZeros().toPlainString()
                            + " " + ing.unit());
                }
                if (capped.signum() <= 0) continue;

                plans.add(new LinePlan(ingredientId, line.reason(), capped, ing));
                actualTotal = actualTotal.add(capped);
            }

            if (actualTotal.signum() <= 0) {
                markFailed(forecast, "No available ingredients in stock to formulate");
                return;
            }

            deleteExistingLines(forecast.getId());

            List<FeedFormulationForecastLine> lines = new ArrayList<>();
            BigDecimal weightedCpSum = BigDecimal.ZERO;

            for (LinePlan plan : plans) {
                BigDecimal newPct = plan.qty.divide(actualTotal, 6, RoundingMode.HALF_UP)
                        .multiply(HUNDRED)
                        .setScale(4, RoundingMode.HALF_UP);
                BigDecimal cp = plan.ing.crudeProteinPct();
                if (cp != null) {
                    weightedCpSum = weightedCpSum.add(newPct.multiply(cp));
                }
                lines.add(FeedFormulationForecastLine.builder()
                        .forecastId(forecast.getId())
                        .ingredientId(plan.ingredientId)
                        .ingredientName(plan.ing.name())
                        .crudeProteinPct(cp)
                        .inclusionPercent(newPct)
                        .calculatedQuantityKg(plan.qty)
                        .aiExplanation(plan.reason)
                        .build());
            }
            lineRepo.saveAll(lines);

            BigDecimal weightedCp = weightedCpSum.signum() > 0
                    ? weightedCpSum.divide(HUNDRED, 4, RoundingMode.HALF_UP)
                    : null;

            List<String> errors = new ArrayList<>();
            if (result.validationErrors() != null) errors.addAll(result.validationErrors());
            errors.addAll(clampWarnings);

            forecast.setResponseSnapshot(jsonSerializer.serialize(result.proposal()));
            forecast.setValidationResult(jsonSerializer.serialize(errors));
            forecast.setComputedCpValue(weightedCp);
            forecast.setStatus(errors.isEmpty() ? AiForecastStatus.VALIDATED : AiForecastStatus.GENERATED);
            forecast.setGeneratedAt(LocalDateTime.now());
            forecast.setErrorDetails(null);

            forecast = forecastRepo.save(forecast);

            log.info("AI forecast {} generated — status={} lines={} formulatedKg={} warnings={}",
                    forecast.getId(), forecast.getStatus(), lines.size(), actualTotal, clampWarnings.size());
        } catch (Exception e) {
            log.error("AI forecast {} failed: {}", forecast.getId(), e.getMessage(), e);
            try {
                markFailed(forecast, e.getMessage());
            } catch (Exception ex) {
                log.error("Failed to mark AI forecast {} FAILED: {}", forecast.getId(), ex.getMessage());
            }
        }
    }

    private record LinePlan(UUID ingredientId, String reason, BigDecimal qty,
                            FeedAiContext.AvailableIngredientLine ing) {}

    private static boolean isTerminal(AiForecastStatus status) {
        return status == AiForecastStatus.VALIDATED
                || status == AiForecastStatus.GENERATED
                || status == AiForecastStatus.APPROVED
                || status == AiForecastStatus.REJECTED
                || status == AiForecastStatus.PRODUCED;
    }

    private void markFailed(FeedFormulationForecast forecast, String message) {
        forecast.setStatus(AiForecastStatus.FAILED);
        forecast.setErrorDetails(message);
        forecastRepo.save(forecast);
    }

    private void deleteExistingLines(UUID forecastId) {
        List<FeedFormulationForecastLine> existing =
                lineRepo.findByForecastIdOrderByInclusionPercentDesc(forecastId);
        if (!existing.isEmpty()) lineRepo.deleteAll(existing);
    }
}