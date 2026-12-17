package com.agriva.feeding.service.impl;

import com.agriva.feeding.ai.FeedAiContext;
import com.agriva.feeding.ai.FeedAiProvider;
import com.agriva.feeding.ai.FeedAiRequestEvent;
import com.agriva.feeding.ai.FeedAiRequestPublisher;
import com.agriva.feeding.ai.SpeciesGrowthFallback;
import com.agriva.feeding.calculator.DemandForecastInput;
import com.agriva.feeding.calculator.DemandForecastResult;
import com.agriva.feeding.calculator.DemandForecastStrategyRegistry;
import com.agriva.feeding.calculator.GrowthStageResult;
import com.agriva.feeding.calculator.SpeciesKey;
import com.agriva.feeding.config.FeedAiProperties;
import com.agriva.feeding.mapper.AiForecastMapper;
import com.agriva.feeding.model.dto.request.AiFormulationForecastRequest;
import com.agriva.feeding.model.dto.request.ProduceFeedFromAiForecastRequest;
import com.agriva.feeding.model.dto.response.AiFormulationForecastResponse;
import com.agriva.feeding.model.dto.response.ProduceFeedFromAiForecastResponse;
import com.agriva.feeding.model.entity.FeedFormulationForecast;
import com.agriva.feeding.model.entity.FeedFormulationForecastLine;
import com.agriva.feeding.model.entity.FormulationTemplate;
import com.agriva.feeding.model.entity.Ingredient;
import com.agriva.feeding.model.entity.IngredientStock;
import com.agriva.feeding.model.enums.AiForecastStatus;
import com.agriva.feeding.model.enums.NutrientCode;
import com.agriva.feeding.port.ConsumerSnapshot;
import com.agriva.feeding.port.ConsumerType;
import com.agriva.feeding.port.FeedConsumerPort;
import com.agriva.feeding.port.FisheryCohortPort;
import com.agriva.feeding.port.FisheryGrowthSamplePort;
import com.agriva.feeding.repository.FeedFormulationForecastLineRepository;
import com.agriva.feeding.repository.FeedFormulationForecastRepository;
import com.agriva.feeding.repository.FormulationTemplateRepository;
import com.agriva.feeding.repository.IngredientRepository;
import com.agriva.feeding.repository.IngredientStockRepository;
import com.agriva.feeding.service.AiFormulationForecastService;
import com.agriva.feeding.service.ProductionService;
import com.agriva.feeding.service.SpeciesRequirementService;
import com.agriva.feeding.utils.FeedJsonSerializer;
import com.agriva.feeding.utils.IngredientCrudeProteinResolver;
import com.agriva.feeding.utils.TemplateCpResolver;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.PondNotFoundException;
import com.agriva.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "agriva.feeding.ai.enabled", havingValue = "true", matchIfMissing = true)
public class AiFormulationForecastServiceImpl implements AiFormulationForecastService {

    private static final Set<String> POULTRY_SPECIES = Set.of(
            "BROILER", "LAYER", "TURKEY", "DUCK", "QUAIL", "CHICKEN");
    private static final Set<String> FISHERY_SPECIES = Set.of(
            "TILAPIA", "CATFISH", "CARP", "TROUT", "SEABASS", "SALMON");
    private static final Set<String> POULTRY_ONLY_PRODUCTION_TYPES = Set.of(
            "BROILER", "LAYER", "TURKEY", "DUCK");

    private final FeedFormulationForecastRepository forecastRepo;
    private final FeedFormulationForecastLineRepository lineRepo;
    private final IngredientRepository ingredientRepo;
    private final IngredientStockRepository stockRepo;
    private final FisheryCohortPort cohortPort;
    private final FisheryGrowthSamplePort growthSamplePort;
    private final List<FeedConsumerPort> consumerPorts;
    private final FeedAiProvider provider;
    private final FeedAiRequestPublisher publisher;
    private final AiForecastMapper mapper;
    private final SpeciesRequirementService speciesRequirementService;
    private final FeedJsonSerializer jsonSerializer;
    private final FeedAiProperties properties;
    private final DemandForecastStrategyRegistry strategyRegistry;
    private final FormulationTemplateRepository templateRepository;
    private final TemplateCpResolver templateCpResolver;
    private final IngredientCrudeProteinResolver cpResolver;
    private final ProductionService productionService;

    private record GrowthStagesPlan(
            List<AiFormulationForecastResponse.GrowthStage> stages,
            BigDecimal totalFeedKg,
            int totalDays,
            BigDecimal averageDailyFeedKg,
            String algorithmVersion) {}

    @Override
    @Transactional
    public AiFormulationForecastResponse requestForecast(AiFormulationForecastRequest request,
                                                         UUID farmId, UUID userId) {
        validateRequest(request);

        int limit = properties.getDailyRequestLimit();
        if (limit > 0) {
            long todayCount = forecastRepo.countByFarmIdCreatedSince(
                    farmId, LocalDate.now().atStartOfDay());
            if (todayCount >= limit) {
                throw new BusinessException("Daily AI forecast limit reached (" + limit
                        + " per farm per day). Please try again tomorrow.");
            }
        }

        ConsumerType consumerType = request.getConsumerType();
        String speciesUpper = request.getSpecies().trim().toUpperCase();

        prefillFromPond(request, farmId);
        prefillFromPoultryHouse(request, farmId);

        if (request.getNumberOfHead() == null || request.getNumberOfHead() <= 0)
            throw new BusinessException("Number of head is required");
        if (request.getInitialWeightKg() == null || request.getInitialWeightKg().signum() <= 0)
            throw new BusinessException("Initial weight is required");
        if (request.getTargetWeightKg() == null || request.getTargetWeightKg().signum() <= 0)
            throw new BusinessException("Target weight is required");
        if (request.getTargetWeightKg().compareTo(request.getInitialWeightKg()) <= 0)
            throw new BusinessException("Target weight must be greater than initial weight");

        validateConsumerTypeAndSpecies(consumerType, speciesUpper, request.getProductionType());

        int headCount = safeHeadCount(request.getNumberOfHead());
        UUID templateId = resolveOrAttachDefaultTemplate(
                farmId, speciesUpper, request.getFormulaTemplateId());

        DemandForecastInput input = new DemandForecastInput(
                farmId, speciesUpper, headCount,
                request.getInitialWeightKg(), request.getTargetWeightKg(),
                request.getWaterTemperatureC(), request.getTargetCpValue(),
                templateId, consumerType,
                normalizeUpper(request.getProductionType()),
                normalizeUpper(request.getGrowthStage()),
                request.getForecastPeriodDays(), null);

        GrowthStagesPlan plan = computeGrowthStages(input, consumerType, speciesUpper, headCount);
        BigDecimal totalFeedKg = plan.totalFeedKg();
        if (request.getTargetQuantityKg() != null && request.getTargetQuantityKg().signum() > 0) {
            totalFeedKg = request.getTargetQuantityKg();
            // Re-normalize stages to the overridden total so per-head figures add up.
            plan = rescaleStages(plan, totalFeedKg);
        }

        BigDecimal computedCp = templateCpResolver.computeBlendCp(farmId, templateId);
        FeedAiContext ctx = buildContext(request, speciesUpper, totalFeedKg, farmId, userId);

        FeedFormulationForecast forecast = FeedFormulationForecast.builder()
                .farmId(farmId)
                .consumerType(consumerType)
                .cohortId(request.getCohortId())
                .species(speciesUpper)
                .productionType(normalizeUpper(request.getProductionType()))
                .growthStage(normalizeUpper(request.getGrowthStage()))
                .numberOfHead(request.getNumberOfHead())
                .initialWeightKg(request.getInitialWeightKg())
                .targetWeightKg(request.getTargetWeightKg())
                .waterTemperatureC(request.getWaterTemperatureC())
                .targetCpValue(request.getTargetCpValue())
                .targetQuantityKg(totalFeedKg)
                .formulationName(request.getFormulationName())
                .productionDate(request.getProductionDate() != null
                        ? request.getProductionDate() : LocalDate.now())
                .computedCpValue(computedCp)
                .growthStagesJson(jsonSerializer.serialize(plan.stages()))
                .totalRequirementsJson(jsonSerializer.serialize(
                        AiFormulationForecastResponse.TotalRequirements.builder()
                                .totalFeedRequired(plan.totalFeedKg())
                                .totalDaysRequired(plan.totalDays())
                                .averageDailyFeed(plan.averageDailyFeedKg())
                                .build()))
                .provider(provider.providerName())
                .model(provider.modelName())
                .promptVersion("v1")
                .status(AiForecastStatus.PENDING)
                .createdByUserId(userId)
                .retryCount(0)
                .requestSnapshot(jsonSerializer.serialize(ctx))
                .build();

        FeedFormulationForecast saved = forecastRepo.save(forecast);
        publishAfterCommit(new FeedAiRequestEvent(
                saved.getId(), farmId, userId, LocalDateTime.now()));

        log.info("AI forecast {} queued (species={}, algorithm={}, totalFeedKg={})",
                saved.getId(), speciesUpper, plan.algorithmVersion(), totalFeedKg);
        return mapper.toResponse(saved, List.of());
    }

    private GrowthStagesPlan computeGrowthStages(DemandForecastInput input,
                                                 ConsumerType consumerType,
                                                 String species,
                                                 int headCount) {
        try {
            DemandForecastResult result = strategyRegistry.calculate(input);
            validateResult(result);
            return normaliseFromStrategy(result, input.headCount());
        } catch (BusinessException e) {
            if (isUnsupportedSpecies(e.getMessage())) {
                log.warn("Species '{}' unsupported by strategy registry — using fallback growth model",
                        species);
                return fromFallback(SpeciesGrowthFallback.calculate(
                        consumerType, species, headCount,
                        input.initialWeightKg(), input.targetWeightKg()));
            }
            throw e;
        }
    }

    private static boolean isUnsupportedSpecies(String msg) {
        if (msg == null) return false;
        String lower = msg.toLowerCase();
        return lower.contains("not supported") || lower.contains("unsupported");
    }

    private GrowthStagesPlan normaliseFromStrategy(DemandForecastResult r, int headCount) {
        BigDecimal hc = BigDecimal.valueOf(Math.max(1, headCount));
        BigDecimal totalPerHead = r.totalFeedKg().divide(hc, 6, RoundingMode.HALF_UP);

        BigDecimal rawSum = r.stages().stream()
                .map(s -> s.feedConsumedKg() == null ? BigDecimal.ZERO : s.feedConsumedKg())
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<AiFormulationForecastResponse.GrowthStage> stages = new ArrayList<>();
        BigDecimal remaining = totalPerHead;

        for (int i = 0; i < r.stages().size(); i++) {
            GrowthStageResult s = r.stages().get(i);
            BigDecimal rawFeed = s.feedConsumedKg() == null ? BigDecimal.ZERO : s.feedConsumedKg();

            BigDecimal perHead;
            if (i == r.stages().size() - 1) {
                perHead = remaining;
            } else if (rawSum.signum() > 0) {
                BigDecimal ratio = rawFeed.divide(rawSum, 6, RoundingMode.HALF_UP);
                perHead = totalPerHead.multiply(ratio).setScale(6, RoundingMode.HALF_UP);
                remaining = remaining.subtract(perHead);
            } else {
                perHead = totalPerHead.divide(
                        BigDecimal.valueOf(r.stages().size()), 6, RoundingMode.HALF_UP);
                remaining = remaining.subtract(perHead);
            }

            // GrowthStageResult.daysInStage() is a primitive int — use Math.max directly.
            int days = Math.max(1, s.daysInStage());
            BigDecimal daily = perHead.divide(BigDecimal.valueOf(days), 6, RoundingMode.HALF_UP);

            stages.add(AiFormulationForecastResponse.GrowthStage.builder()
                    .stageName(s.stageName())
                    .startWeight(s.startWeightKg())
                    .endWeight(s.endWeightKg())
                    .daysInStage(days)
                    .feedConsumed(perHead)
                    .dailyFeedRequirement(daily)
                    .feedingTimesPerDay(s.feedingTimesPerDay())
                    .build());
        }

        return new GrowthStagesPlan(
                stages,
                r.totalFeedKg(),
                r.totalDays(),
                r.averageDailyFeedKg(),
                r.algorithmVersion());
    }

    private GrowthStagesPlan fromFallback(SpeciesGrowthFallback.Result f) {
        List<AiFormulationForecastResponse.GrowthStage> stages = new ArrayList<>();
        for (SpeciesGrowthFallback.GrowthStage s : f.stages()) {
            stages.add(AiFormulationForecastResponse.GrowthStage.builder()
                    .stageName(s.stageName())
                    .startWeight(s.startWeightKg())
                    .endWeight(s.endWeightKg())
                    .daysInStage(s.daysInStage())
                    .feedConsumed(s.feedConsumedKg())
                    .dailyFeedRequirement(s.dailyFeedRequirementKg())
                    .feedingTimesPerDay(s.feedingTimesPerDay())
                    .build());
        }
        return new GrowthStagesPlan(
                stages, f.totalFeedKg(), f.totalDays(), f.averageDailyFeedKg(),
                f.algorithmVersion());
    }

    private GrowthStagesPlan rescaleStages(GrowthStagesPlan plan, BigDecimal newTotalFeedKg) {
        BigDecimal oldTotal = plan.totalFeedKg();
        if (oldTotal.signum() <= 0) return plan;

        BigDecimal factor = newTotalFeedKg.divide(oldTotal, 8, RoundingMode.HALF_UP);
        List<AiFormulationForecastResponse.GrowthStage> scaled = plan.stages().stream()
                .map(s -> AiFormulationForecastResponse.GrowthStage.builder()
                        .stageName(s.getStageName())
                        .startWeight(s.getStartWeight())
                        .endWeight(s.getEndWeight())
                        .daysInStage(s.getDaysInStage())
                        .feedConsumed(s.getFeedConsumed() == null ? null
                                : s.getFeedConsumed().multiply(factor).setScale(6, RoundingMode.HALF_UP))
                        .dailyFeedRequirement(s.getDailyFeedRequirement() == null ? null
                                : s.getDailyFeedRequirement().multiply(factor).setScale(6, RoundingMode.HALF_UP))
                        .feedingTimesPerDay(s.getFeedingTimesPerDay())
                        .build())
                .collect(Collectors.toList());

        BigDecimal newAvg = newTotalFeedKg.divide(
                BigDecimal.valueOf(Math.max(1, plan.totalDays())), 4, RoundingMode.HALF_UP);

        return new GrowthStagesPlan(
                scaled, newTotalFeedKg, plan.totalDays(), newAvg, plan.algorithmVersion());
    }

    private void validateRequest(AiFormulationForecastRequest request) {
        if (request == null) throw new BusinessException("Request body is required");
        if (request.getConsumerType() == null) throw new BusinessException("consumerType is required");
        if (request.getSpecies() == null || request.getSpecies().isBlank())
            throw new BusinessException("species is required");
        if (request.getSpecies().length() > 50)
            throw new BusinessException("species must be 50 characters or less");
    }

    private void validateConsumerTypeAndSpecies(ConsumerType consumerType,
                                                String speciesUpper,
                                                String productionType) {
        if (POULTRY_SPECIES.contains(speciesUpper) && consumerType != ConsumerType.POULTRY) {
            throw new BusinessException("Species '" + speciesUpper
                    + "' requires consumer type POULTRY (got " + consumerType + ").");
        }
        if (FISHERY_SPECIES.contains(speciesUpper) && consumerType != ConsumerType.FISHERY) {
            throw new BusinessException("Species '" + speciesUpper
                    + "' requires consumer type FISHERY (got " + consumerType + ").");
        }
        String pt = normalizeUpper(productionType);
        if (consumerType == ConsumerType.FISHERY
                && pt != null && POULTRY_ONLY_PRODUCTION_TYPES.contains(pt)) {
            throw new BusinessException("Production type '" + pt
                    + "' is for poultry and cannot be used with FISHERY.");
        }
    }

    private void prefillFromPond(AiFormulationForecastRequest request, UUID farmId) {
        if (request.getConsumerType() != ConsumerType.FISHERY) return;
        if (request.getCohortId() == null) return;

        FisheryCohortPort.CohortSnapshot snapshot = cohortPort
                .pondCohort(farmId, request.getCohortId())
                .orElseThrow(() -> new PondNotFoundException(
                        "Pond not found on this farm: " + request.getCohortId()));

        if (request.getNumberOfHead() == null) {
            if (snapshot.headcount() <= 0L) {
                throw new BusinessException("Pond '" + snapshot.pondName()
                        + "' has no live stock — provide numberOfHead explicitly or stock the pond first");
            }
            request.setNumberOfHead(snapshot.headcount());
        }

        if (request.getInitialWeightKg() == null) {
            String species = request.getSpecies() == null ? "" : request.getSpecies();
            BigDecimal avgGrams = growthSamplePort
                    .latestAverageWeightGrams(farmId, snapshot.pondId(), species, LocalDate.now())
                    .orElse(null);
            if (avgGrams == null) {
                throw new BusinessException("No growth sample for species '" + species
                        + "' on pond '" + snapshot.pondName()
                        + "' — provide initialWeightKg explicitly or record a sample first");
            }
            request.setInitialWeightKg(avgGrams.divide(BigDecimal.valueOf(1000), 4, RoundingMode.HALF_UP));
        }
    }

    private void prefillFromPoultryHouse(AiFormulationForecastRequest request, UUID farmId) {
        if (request.getConsumerType() != ConsumerType.POULTRY) return;
        if (request.getCohortId() == null) return;

        FeedConsumerPort port = consumerPorts.stream()
                .filter(p -> p.consumerType() == ConsumerType.POULTRY)
                .findFirst()
                .orElseThrow(() -> new BusinessException("No POULTRY consumer port registered"));

        List<ConsumerSnapshot> cohorts = port.cohortSnapshots(farmId, request.getCohortId());
        boolean needHead = request.getNumberOfHead() == null;
        boolean needWeight = request.getInitialWeightKg() == null;
        if (cohorts.isEmpty() && (needHead || needWeight)) {
            throw new BusinessException("Poultry house " + request.getCohortId()
                    + " has no active batches — provide numberOfHead/initialWeightKg explicitly");
        }
        if (needHead) {
            long total = cohorts.stream().mapToLong(ConsumerSnapshot::headcount).sum();
            if (total <= 0L) throw new BusinessException("Poultry house cohorts have zero live head");
            request.setNumberOfHead(total);
        }
        if (needWeight) {
            request.setInitialWeightKg(averageInitialWeightKgFromCohorts(cohorts, request.getCohortId()));
        }
    }

    private BigDecimal averageInitialWeightKgFromCohorts(List<ConsumerSnapshot> cohorts, UUID houseId) {
        BigDecimal totalBiomassKg = BigDecimal.ZERO;
        long weightBase = 0L;
        for (ConsumerSnapshot c : cohorts) {
            if (c.biomassKg() == null || c.headcount() <= 0L) continue;
            totalBiomassKg = totalBiomassKg.add(c.biomassKg());
            weightBase += c.headcount();
        }
        if (weightBase == 0L) {
            throw new BusinessException("No biomass data for poultry house " + houseId
                    + " cohorts — provide initialWeightKg explicitly");
        }
        return totalBiomassKg.divide(BigDecimal.valueOf(weightBase), 4, RoundingMode.HALF_UP);
    }

    private UUID resolveOrAttachDefaultTemplate(UUID farmId, String species, UUID requestedTemplateId) {
        if (requestedTemplateId != null) {
            templateRepository.findByIdOrSystemForFarm(requestedTemplateId, farmId)
                    .orElseThrow(() -> new BusinessException(
                            "Formulation template not found or not accessible for this farm"));
            return requestedTemplateId;
        }
        String expectedName = SpeciesKey.defaultTemplateNameFor(species);
        return templateRepository.findSystemTemplatesLive().stream()
                .filter(t -> expectedName.equals(t.getName()))
                .findFirst()
                .map(FormulationTemplate::getId)
                .orElse(null);
    }

    private static int safeHeadCount(Long numberOfHead) {
        if (numberOfHead == null) throw new BusinessException("Number of head is required");
        if (numberOfHead > Integer.MAX_VALUE)
            throw new BusinessException("Number of head must not exceed " + Integer.MAX_VALUE);
        return numberOfHead.intValue();
    }

    private static void validateResult(DemandForecastResult result) {
        if (result == null
                || result.stages() == null || result.stages().isEmpty()
                || result.totalDays() <= 0
                || result.totalFeedKg() == null || result.totalFeedKg().signum() < 0) {
            throw new BusinessException("Forecaster returned an empty or invalid result");
        }
    }

    private FeedAiContext buildContext(AiFormulationForecastRequest request,
                                       String speciesUpper,
                                       BigDecimal totalFeedKg,
                                       UUID farmId, UUID userId) {
        List<Ingredient> ingredients = ingredientRepo.findAllByFarmIdLive(farmId);
        Map<UUID, BigDecimal> stockById = stockRepo.findAllByFarmId(farmId).stream()
                .collect(Collectors.toMap(
                        IngredientStock::getIngredientId,
                        s -> s.getQuantityOnHand() == null
                                ? BigDecimal.ZERO : s.getQuantityOnHand(),
                        (a, b) -> a));

        // Resolve CP via IngredientCrudeProteinResolver (falls back to name-based map
        // when ingredient.crudeProteinPct is null).
        Map<UUID, BigDecimal> cpById = cpResolver.resolveByIngredientId(farmId);

        List<FeedAiContext.AvailableIngredientLine> available = ingredients.stream()
                .map(i -> new FeedAiContext.AvailableIngredientLine(
                        i.getId(), i.getName(), i.getUnit().name(),
                        stockById.getOrDefault(i.getId(), BigDecimal.ZERO),
                        i.getCostPerUnit(), cpById.get(i.getId())))
                .filter(l -> l.quantityOnHand().signum() > 0)
                .toList();

        Map<NutrientCode, SpeciesRequirementService.NutrientTarget> reqMap =
                speciesRequirementService.resolve(
                        request.getConsumerType(),
                        speciesUpper,
                        normalizeUpper(request.getProductionType()),
                        normalizeUpper(request.getGrowthStage()));
        List<FeedAiContext.NutrientRequirementLine> requirements = new ArrayList<>();
        reqMap.forEach((code, target) -> requirements.add(
                new FeedAiContext.NutrientRequirementLine(
                        code, target.minimum(), target.target(),
                        target.maximum(), target.unit())));

        long currentCount = request.getNumberOfHead() == null ? 0L : request.getNumberOfHead();
        BigDecimal avgWeightG = request.getInitialWeightKg() == null
                ? null : request.getInitialWeightKg().multiply(BigDecimal.valueOf(1000));
        BigDecimal biomassKg = (request.getInitialWeightKg() != null && currentCount > 0)
                ? request.getInitialWeightKg().multiply(BigDecimal.valueOf(currentCount))
                : null;

        return new FeedAiContext(
                farmId, userId, request.getConsumerType(), request.getCohortId(),
                speciesUpper, normalizeUpper(request.getProductionType()),
                normalizeUpper(request.getGrowthStage()),
                currentCount, avgWeightG, biomassKg, totalFeedKg,
                available, requirements);
    }

    private static String normalizeUpper(String s) {
        return (s == null || s.isBlank()) ? null : s.trim().toUpperCase();
    }

    private void publishAfterCommit(FeedAiRequestEvent event) {
        Runnable action = () -> {
            try {
                publisher.publish(event);
            } catch (Exception e) {
                log.error("Failed to publish AI forecast event for forecast {}: {}",
                        event.forecastId(), e.getMessage(), e);
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { action.run(); }
            });
        } else {
            action.run();
        }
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
            throw new BusinessException("Only VALIDATED or GENERATED forecasts can be approved (current="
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
        List<FeedFormulationForecastLine> lines =
                lineRepo.findByForecastIdOrderByInclusionPercentDesc(id);

        f.setStatus(AiForecastStatus.REJECTED);
        f.setRejectReason(reason);
        AiFormulationForecastResponse snapshot = mapper.toResponse(f, lines);

        lineRepo.deleteAll(lines);
        forecastRepo.delete(f);
        forecastRepo.flush();

        log.info("AI forecast {} rejected and hard-deleted by user {}", id, userId);
        return snapshot;
    }

    @Override
    @Transactional
    public AiFormulationForecastResponse retry(UUID id, UUID farmId, UUID userId) {
        FeedFormulationForecast f = load(id, farmId);
        if (f.getStatus() != AiForecastStatus.FAILED
                && f.getStatus() != AiForecastStatus.PENDING) {
            throw new BusinessException("Only FAILED or PENDING forecasts can be retried");
        }
        if (f.getRequestSnapshot() == null || f.getRequestSnapshot().isBlank()) {
            throw new BusinessException("Cannot retry forecast " + id + ": original request context is missing");
        }
        f.setStatus(AiForecastStatus.PENDING);
        f.setErrorDetails(null);
        f.setRetryCount((f.getRetryCount() == null ? 0 : f.getRetryCount()) + 1);
        forecastRepo.save(f);

        publishAfterCommit(new FeedAiRequestEvent(f.getId(), farmId, userId, LocalDateTime.now()));
        log.info("AI forecast {} re-queued (retry {})", f.getId(), f.getRetryCount());
        return mapper.toResponse(f, lineRepo.findByForecastIdOrderByInclusionPercentDesc(id));
    }

    @Override
    @Transactional
    public ProduceFeedFromAiForecastResponse produceFromAiForecast(UUID id,
                                                                   ProduceFeedFromAiForecastRequest request,
                                                                   UUID farmId, UUID userId,
                                                                   String idempotencyKey) {
        FeedFormulationForecast f = load(id, farmId);
        if (f.getStatus() != AiForecastStatus.APPROVED) {
            throw new BusinessException(
                    "Only APPROVED AI forecasts can be produced (current=" + f.getStatus() + ")");
        }
        if (f.getProducedFormulationId() != null && f.getProducedBatchId() != null
                && (idempotencyKey == null || idempotencyKey.isBlank())) {
            throw new BusinessException(
                    "This AI forecast has already been produced. "
                            + "Replay with the original Idempotency-Key, or reject and re-request.");
        }

        List<FeedFormulationForecastLine> lines =
                lineRepo.findByForecastIdOrderByInclusionPercentDesc(id);
        if (lines.isEmpty()) {
            throw new BusinessException("AI forecast has no ingredient lines");
        }

        ProduceFeedFromAiForecastResponse resp = productionService.produceFromAiForecast(
                f, lines, request, farmId, userId, idempotencyKey);

        f.setStatus(AiForecastStatus.PRODUCED);
        f.setProducedFormulationId(resp.getFormulation().getId());
        f.setProducedBatchId(resp.getFeedBatch().getId());
        forecastRepo.save(f);
        return resp;
    }

    private FeedFormulationForecast load(UUID id, UUID farmId) {
        return forecastRepo.findByIdAndFarmIdLive(id, farmId)
                .orElseThrow(() -> new ResourceNotFoundException("AI forecast not found: " + id));
    }
}