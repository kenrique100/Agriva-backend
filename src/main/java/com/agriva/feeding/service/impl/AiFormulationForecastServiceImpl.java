package com.agriva.feeding.service.impl;

import com.agriva.feeding.ai.FeedAiContext;
import com.agriva.feeding.ai.FeedAiProvider;
import com.agriva.feeding.ai.FeedAiRequestEvent;
import com.agriva.feeding.ai.FeedAiRequestPublisher;
import com.agriva.feeding.model.dto.request.AiFormulationForecastRequest;
import com.agriva.feeding.model.dto.response.AiFormulationForecastResponse;
import com.agriva.feeding.model.entity.FeedFormulationForecast;
import com.agriva.feeding.model.entity.Ingredient;
import com.agriva.feeding.model.entity.IngredientStock;
import com.agriva.feeding.model.enums.AiForecastStatus;
import com.agriva.feeding.model.enums.NutrientCode;
import com.agriva.feeding.port.ConsumerType;
import com.agriva.feeding.port.FisheryCohortPort;
import com.agriva.feeding.repository.FeedFormulationForecastLineRepository;
import com.agriva.feeding.repository.FeedFormulationForecastRepository;
import com.agriva.feeding.repository.IngredientRepository;
import com.agriva.feeding.repository.IngredientStockRepository;
import com.agriva.feeding.service.AiFormulationForecastService;
import com.agriva.feeding.service.SpeciesRequirementService;
import com.agriva.feeding.utils.AiForecastMapper;
import com.agriva.feeding.utils.FeedJsonSerializer;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "agriva.feeding.ai.enabled", havingValue = "true")
public class AiFormulationForecastServiceImpl implements AiFormulationForecastService {

    private final FeedFormulationForecastRepository forecastRepo;
    private final FeedFormulationForecastLineRepository lineRepo;
    private final IngredientRepository ingredientRepo;
    private final IngredientStockRepository stockRepo;
    private final FisheryCohortPort cohortPort;
    private final FeedAiProvider provider;
    private final FeedAiRequestPublisher publisher;
    private final AiForecastMapper mapper;
    private final SpeciesRequirementService speciesRequirementService;
    private final FeedJsonSerializer jsonSerializer;

    @Override
    @Transactional
    public AiFormulationForecastResponse requestForecast(AiFormulationForecastRequest request,
                                                         UUID farmId, UUID userId) {
        FeedAiContext ctx = buildContext(request, farmId, userId);

        FeedFormulationForecast forecast = FeedFormulationForecast.builder()
                .farmId(farmId)
                .consumerType(request.getConsumerType())
                .cohortId(request.getCohortId())
                .species(request.getSpecies())
                .productionType(request.getProductionType())
                .growthStage(request.getGrowthStage())
                .targetQuantityKg(request.getTargetQuantityKg())
                .provider(provider.providerName())
                .model(provider.modelName())
                .promptVersion("v1")
                .status(AiForecastStatus.PENDING)
                .createdByUserId(userId)
                .retryCount(0)
                .requestSnapshot(jsonSerializer.serialize(ctx))
                .build();
        FeedFormulationForecast saved = forecastRepo.save(forecast);

        publisher.publish(new FeedAiRequestEvent(
                saved.getId(), farmId, userId, LocalDateTime.now()));

        log.info("AI forecast {} queued for async generation (provider={}, model={})",
                saved.getId(), saved.getProvider(), saved.getModel());

        return mapper.toResponse(saved, List.of());
    }

    @Override
    @Transactional(readOnly = true)
    public AiFormulationForecastResponse get(UUID id, UUID farmId) {
        FeedFormulationForecast f = load(id, farmId);
        return mapper.toResponse(f, lineRepo.findByForecastIdOrderByInclusionPercentDesc(id));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AiFormulationForecastResponse> list(UUID farmId, Pageable pageable) {
        return forecastRepo.findByFarmIdLive(farmId, pageable)
                .map(f -> mapper.toResponse(f, List.of()));
    }

    @Override
    @Transactional
    public AiFormulationForecastResponse approve(UUID id, UUID farmId, UUID userId) {
        FeedFormulationForecast f = load(id, farmId);
        if (f.getStatus() != AiForecastStatus.VALIDATED
                && f.getStatus() != AiForecastStatus.GENERATED) {
            throw new BusinessException(
                    "Only VALIDATED or GENERATED forecasts can be approved (current="
                            + f.getStatus() + ")");
        }
        f.setStatus(AiForecastStatus.APPROVED);
        f.setApprovedAt(LocalDateTime.now());
        f.setApprovedByUserId(userId);
        forecastRepo.save(f);
        return mapper.toResponse(f, lineRepo.findByForecastIdOrderByInclusionPercentDesc(id));
    }

    @Override
    @Transactional
    public AiFormulationForecastResponse reject(UUID id, UUID farmId, UUID userId, String reason) {
        FeedFormulationForecast f = load(id, farmId);
        if (f.getStatus() == AiForecastStatus.PRODUCED) {
            throw new BusinessException("Cannot reject a PRODUCED forecast");
        }
        f.setStatus(AiForecastStatus.REJECTED);
        f.setRejectReason(reason);
        forecastRepo.save(f);
        return mapper.toResponse(f, lineRepo.findByForecastIdOrderByInclusionPercentDesc(id));
    }

    @Override
    @Transactional
    public AiFormulationForecastResponse retry(UUID id, UUID farmId, UUID userId) {
        FeedFormulationForecast f = load(id, farmId);
        if (f.getStatus() != AiForecastStatus.FAILED) {
            throw new BusinessException("Only FAILED forecasts can be retried");
        }
        if (f.getRequestSnapshot() == null || f.getRequestSnapshot().isBlank()) {
            throw new BusinessException(
                    "Cannot retry forecast " + id + ": original request context is missing");
        }
        f.setStatus(AiForecastStatus.PENDING);
        f.setErrorDetails(null);
        f.setRetryCount((f.getRetryCount() == null ? 0 : f.getRetryCount()) + 1);
        forecastRepo.save(f);

        publisher.publish(new FeedAiRequestEvent(
                f.getId(), farmId, userId, LocalDateTime.now()));

        log.info("AI forecast {} re-queued for generation (retry {})",
                f.getId(), f.getRetryCount());

        return mapper.toResponse(f, lineRepo.findByForecastIdOrderByInclusionPercentDesc(id));
    }

    private FeedFormulationForecast load(UUID id, UUID farmId) {
        return forecastRepo.findByIdAndFarmIdLive(id, farmId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "AI forecast not found: " + id));
    }

    private FeedAiContext buildContext(AiFormulationForecastRequest request,
                                       UUID farmId, UUID userId) {
        List<Ingredient> ingredients = ingredientRepo.findAllByFarmIdLive(farmId);
        Map<UUID, BigDecimal> stockById = stockRepo.findAllByFarmId(farmId).stream()
                .collect(Collectors.toMap(
                        IngredientStock::getIngredientId,
                        s -> s.getQuantityOnHand() == null
                                ? BigDecimal.ZERO : s.getQuantityOnHand(),
                        (a, b) -> a));

        List<FeedAiContext.AvailableIngredientLine> available = ingredients.stream()
                .map(i -> new FeedAiContext.AvailableIngredientLine(
                        i.getId(), i.getName(), i.getUnit().name(),
                        stockById.getOrDefault(i.getId(), BigDecimal.ZERO),
                        i.getCostPerUnit(), i.getCrudeProteinPct()))
                .filter(l -> l.quantityOnHand().signum() > 0)
                .toList();

        Map<NutrientCode, SpeciesRequirementService.NutrientTarget> reqMap =
                speciesRequirementService.resolve(
                        request.getConsumerType(),
                        request.getSpecies(),
                        request.getProductionType(),
                        request.getGrowthStage());
        List<FeedAiContext.NutrientRequirementLine> requirements = new ArrayList<>();
        reqMap.forEach((code, target) -> requirements.add(
                new FeedAiContext.NutrientRequirementLine(
                        code, target.minimum(), target.target(),
                        target.maximum(), target.unit())));

        long headcount = 0L;
        BigDecimal avgWeightG = null;
        BigDecimal biomassKg = null;
        if (request.getConsumerType() == ConsumerType.FISHERY && request.getCohortId() != null) {
            var snap = cohortPort.pondCohort(farmId, request.getCohortId()).orElse(null);
            if (snap != null) {
                headcount = snap.headcount();
                avgWeightG = snap.averageWeightGrams();
                if (avgWeightG != null && headcount > 0) {
                    biomassKg = avgWeightG.multiply(BigDecimal.valueOf(headcount))
                            .divide(BigDecimal.valueOf(1000), 4, RoundingMode.HALF_UP);
                }
            }
        }

        return new FeedAiContext(
                farmId, userId, request.getConsumerType(), request.getCohortId(),
                request.getSpecies(), request.getProductionType(), request.getGrowthStage(),
                headcount, avgWeightG, biomassKg, request.getTargetQuantityKg(),
                available, requirements);
    }
}