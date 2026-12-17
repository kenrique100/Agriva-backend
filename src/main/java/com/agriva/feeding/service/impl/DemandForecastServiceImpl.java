package com.agriva.feeding.service.impl;

import com.agriva.feeding.calculator.DemandForecastInput;
import com.agriva.feeding.calculator.DemandForecastResult;
import com.agriva.feeding.calculator.DemandForecastStrategyRegistry;
import com.agriva.feeding.calculator.GrowthStageResult;
import com.agriva.feeding.calculator.SpeciesKey;
import com.agriva.feeding.mapper.DemandForecastMapper;
import com.agriva.feeding.model.dto.request.DemandForecastRequest;
import com.agriva.feeding.model.dto.request.ProduceFeedFromForecastRequest;
import com.agriva.feeding.model.dto.request.UpdateDemandForecastRequest;
import com.agriva.feeding.model.dto.response.DemandForecastResponse;
import com.agriva.feeding.model.dto.response.ProduceFeedFromForecastResponse;
import com.agriva.feeding.model.entity.DemandForecast;
import com.agriva.feeding.model.entity.DemandForecastStage;
import com.agriva.feeding.model.entity.FarmFeedStore;
import com.agriva.feeding.model.entity.FormulationTemplate;
import com.agriva.feeding.port.ConsumerSnapshot;
import com.agriva.feeding.port.ConsumerType;
import com.agriva.feeding.port.FeedConsumerPort;
import com.agriva.feeding.port.FisheryCohortPort;
import com.agriva.feeding.port.FisheryGrowthSamplePort;
import com.agriva.feeding.repository.DemandForecastRepository;
import com.agriva.feeding.repository.DemandForecastStageRepository;
import com.agriva.feeding.repository.FeedBatchRepository;
import com.agriva.feeding.repository.FormulationRepository;
import com.agriva.feeding.repository.FormulationTemplateRepository;
import com.agriva.feeding.service.DemandForecastService;
import com.agriva.feeding.service.FeedLotService;
import com.agriva.feeding.service.FeedStoreService;
import com.agriva.feeding.service.ProductionService;
import com.agriva.feeding.utils.FeedJsonSerializer;
import com.agriva.feeding.utils.TemplateCpResolver;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.PondNotFoundException;
import com.agriva.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
public class DemandForecastServiceImpl implements DemandForecastService {

    /** Known species per consumer type — kept in sync with DemandForecastStrategyRegistry. */
    private static final Set<String> FISHERY_SPECIES = Set.of(
            "TILAPIA", "CATFISH", "CARP", "TROUT", "SEABASS", "SALMON"
    );
    private static final Set<String> POULTRY_SPECIES = Set.of(
            "BROILER", "LAYER", "TURKEY", "DUCK", "QUAIL", "CHICKEN"
    );

    private final DemandForecastStrategyRegistry strategyRegistry;
    private final DemandForecastRepository forecastRepository;
    private final DemandForecastStageRepository stageRepository;
    private final FormulationTemplateRepository templateRepository;
    private final DemandForecastMapper mapper;
    private final FeedBatchRepository feedBatchRepository;
    private final FormulationRepository formulationRepository;
    private final ProductionService productionService;
    private final FisheryCohortPort cohortPort;
    private final FisheryGrowthSamplePort growthSamplePort;
    private final FeedStoreService feedStoreService;
    private final FeedLotService feedLotService;
    private final List<FeedConsumerPort> consumerPorts;
    private final TemplateCpResolver templateCpResolver;
    private final FeedJsonSerializer jsonSerializer;

    @Override
    @Transactional
    public DemandForecastResponse createForecast(DemandForecastRequest request,
                                                 UUID farmId, UUID userId) {
        prefillFromPond(request, farmId);
        prefillFromPoultryHouse(request, farmId);

        if (request.getTargetWeightKg().compareTo(request.getInitialWeightKg()) <= 0) {
            throw new BusinessException("Target weight must be greater than initial weight");
        }

        ConsumerType consumerType = request.getConsumerType() != null
                ? request.getConsumerType()
                : (request.getPondId() != null ? ConsumerType.FISHERY : ConsumerType.POULTRY);

        validateConsumerTypeAndSpecies(consumerType, request.getSpecies());

        UUID resolvedTemplateId = resolveOrAttachDefaultTemplate(
                farmId, request.getSpecies(), request.getFormulaTemplateId());

        int headCount = safeHeadCount(request.getNumberOfHead());

        DemandForecastInput input = new DemandForecastInput(
                farmId,
                request.getSpecies(),
                headCount,
                request.getInitialWeightKg(),
                request.getTargetWeightKg(),
                request.getWaterTemperatureC(),
                request.getTargetCpValue(),
                resolvedTemplateId,
                consumerType,
                request.getProductionType(),
                request.getGrowthStage(),
                request.getForecastPeriodDays(),
                null);

        DemandForecastResult result = strategyRegistry.calculate(input);
        validateResult(result);

        BigDecimal computedCp = templateCpResolver.computeBlendCp(farmId, resolvedTemplateId);

        BigDecimal available = estimateAvailableFeedKg(farmId);
        boolean shortage = result.totalFeedKg().compareTo(available) > 0;

        DemandForecast forecast = DemandForecast.builder()
                .farmId(farmId)
                .pondId(request.getPondId())
                .houseId(request.getHouseId())
                .consumerType(consumerType)
                .species(request.getSpecies())
                .productionType(request.getProductionType())
                .growthStage(request.getGrowthStage())
                .numberOfHead(request.getNumberOfHead())
                .initialWeightKg(request.getInitialWeightKg())
                .targetWeightKg(request.getTargetWeightKg())
                .waterTemperatureC(request.getWaterTemperatureC())
                .targetCpValue(request.getTargetCpValue())
                .formulaTemplateId(resolvedTemplateId)
                .totalFeedKg(result.totalFeedKg())
                .totalDays(result.totalDays())
                .averageDailyFeedKg(result.averageDailyFeedKg())
                .algorithmVersion(result.algorithmVersion())
                .forecastPeriodDays(request.getForecastPeriodDays())
                .createdByUserId(userId)
                .computedCpValue(computedCp)
                .nutrientSummaryJson(jsonSerializer.serializeNutrientSummary(
                        request.getTargetCpValue(), computedCp))
                .assumptionsJson(jsonSerializer.serialize(result.assumptions()))
                .weeklyBreakdownJson(jsonSerializer.serialize(result.weeklyBreakdown()))
                .monthlyBreakdownJson(jsonSerializer.serialize(result.monthlyBreakdown()))
                .feedShortageFlag(shortage)
                .estimatedAvailableKg(available)
                .build();

        DemandForecast saved = forecastRepository.save(forecast);

        List<DemandForecastStage> stages = buildStages(saved.getId(), result);
        stageRepository.saveAll(stages);

        log.info("Demand forecast {} created for farm {} (consumer={}, species={}, algorithm={}, "
                        + "template={}, totalFeedKg={}, days={}, shortage={})",
                saved.getId(), farmId, consumerType, saved.getSpecies(),
                saved.getAlgorithmVersion(), resolvedTemplateId,
                saved.getTotalFeedKg(), saved.getTotalDays(), shortage);

        return mapper.toResponse(saved, stages);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DemandForecastResponse> listForecasts(UUID farmId, Pageable pageable) {
        Page<DemandForecast> page = forecastRepository.findByFarmIdLive(farmId, pageable);
        if (page.isEmpty()) return page.map(f -> mapper.toResponse(f, List.of()));

        List<UUID> ids = page.getContent().stream().map(DemandForecast::getId).toList();
        Map<UUID, List<DemandForecastStage>> stagesByForecast =
                stageRepository.findByForecastIdInOrderByForecastIdAscStageIndexAsc(ids)
                        .stream()
                        .collect(Collectors.groupingBy(DemandForecastStage::getForecastId));

        return page.map(f -> mapper.toResponse(
                f, stagesByForecast.getOrDefault(f.getId(), List.of())));
    }

    @Override
    @Transactional(readOnly = true)
    public DemandForecastResponse getForecast(UUID id, UUID farmId) {
        DemandForecast forecast = forecastRepository.findByIdAndFarmIdLive(id, farmId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Forecast not found with ID: " + id));
        List<DemandForecastStage> stages =
                stageRepository.findByForecastIdOrderByStageIndexAsc(id);
        return mapper.toResponse(forecast, stages);
    }

    @Override
    @Transactional
    public DemandForecastResponse updateForecast(UUID id,
                                                 UpdateDemandForecastRequest request,
                                                 UUID farmId,
                                                 UUID userId) {
        DemandForecast forecast = forecastRepository
                .findByIdAndFarmIdLiveForUpdate(id, farmId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Forecast not found with ID: " + id));

        if (request.getExpectedVersion() != null
                && !request.getExpectedVersion().equals(forecast.getVersion())) {
            throw new BusinessException(
                    "Forecast was modified by someone else. Reload and try again.");
        }

        assertForecastNotReferenced(id, farmId, "edit");

        prefillFromPond(request, farmId);
        prefillFromPoultryHouse(request, farmId);

        if (request.getTargetWeightKg().compareTo(request.getInitialWeightKg()) <= 0) {
            throw new BusinessException("Target weight must be greater than initial weight");
        }

        ConsumerType consumerType = request.getConsumerType() != null
                ? request.getConsumerType()
                : (request.getPondId() != null ? ConsumerType.FISHERY : ConsumerType.POULTRY);

        validateConsumerTypeAndSpecies(consumerType, request.getSpecies());

        UUID resolvedTemplateId = resolveOrAttachDefaultTemplate(
                farmId, request.getSpecies(), request.getFormulaTemplateId());

        int headCount = safeHeadCount(request.getNumberOfHead());

        DemandForecastInput input = new DemandForecastInput(
                farmId, request.getSpecies(), headCount,
                request.getInitialWeightKg(), request.getTargetWeightKg(),
                request.getWaterTemperatureC(), request.getTargetCpValue(),
                resolvedTemplateId, consumerType,
                request.getProductionType(), request.getGrowthStage(),
                request.getForecastPeriodDays(), null);

        DemandForecastResult result = strategyRegistry.calculate(input);
        validateResult(result);

        BigDecimal computedCp = templateCpResolver.computeBlendCp(farmId, resolvedTemplateId);
        BigDecimal available = estimateAvailableFeedKg(farmId);
        boolean shortage = result.totalFeedKg().compareTo(available) > 0;

        stageRepository.deleteAllByForecastId(id);

        forecast.setConsumerType(consumerType);
        forecast.setSpecies(request.getSpecies());
        forecast.setProductionType(request.getProductionType());
        forecast.setGrowthStage(request.getGrowthStage());
        forecast.setNumberOfHead(request.getNumberOfHead());
        forecast.setInitialWeightKg(request.getInitialWeightKg());
        forecast.setTargetWeightKg(request.getTargetWeightKg());
        forecast.setWaterTemperatureC(request.getWaterTemperatureC());
        forecast.setTargetCpValue(request.getTargetCpValue());
        forecast.setFormulaTemplateId(resolvedTemplateId);
        forecast.setPondId(request.getPondId());
        forecast.setHouseId(request.getHouseId());
        forecast.setTotalFeedKg(result.totalFeedKg());
        forecast.setTotalDays(result.totalDays());
        forecast.setAverageDailyFeedKg(result.averageDailyFeedKg());
        forecast.setAlgorithmVersion(result.algorithmVersion());
        forecast.setForecastPeriodDays(request.getForecastPeriodDays());
        forecast.setComputedCpValue(computedCp);
        forecast.setNutrientSummaryJson(jsonSerializer.serializeNutrientSummary(
                request.getTargetCpValue(), computedCp));
        forecast.setAssumptionsJson(jsonSerializer.serialize(result.assumptions()));
        forecast.setWeeklyBreakdownJson(jsonSerializer.serialize(result.weeklyBreakdown()));
        forecast.setMonthlyBreakdownJson(jsonSerializer.serialize(result.monthlyBreakdown()));
        forecast.setFeedShortageFlag(shortage);
        forecast.setEstimatedAvailableKg(available);

        DemandForecast saved = forecastRepository.save(forecast);
        List<DemandForecastStage> stages = buildStages(saved.getId(), result);
        stageRepository.saveAll(stages);

        log.info("Demand forecast {} updated for farm {} (by={})", id, farmId, userId);
        return mapper.toResponse(saved, stages);
    }

    @Override
    @Transactional
    public void deleteForecast(UUID id, UUID farmId, UUID userId) {
        DemandForecast forecast = forecastRepository
                .findByIdAndFarmIdLiveForUpdate(id, farmId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Forecast not found with ID: " + id));

        assertForecastNotReferenced(id, farmId, "delete");

        forecast.setDeletedAt(LocalDateTime.now());
        forecastRepository.save(forecast);

        log.info("Forecast {} soft-deleted from farm {} by user {}", id, farmId, userId);
    }

    @Override
    public ProduceFeedFromForecastResponse produceFeedFromForecast(
            UUID forecastId,
            ProduceFeedFromForecastRequest request,
            UUID farmId,
            UUID userId,
            String idempotencyKey) {
        return productionService.produceFromForecast(
                forecastId, request, farmId, userId, idempotencyKey);
    }

    @Override
    public ProduceFeedFromForecastResponse replayByKey(UUID farmId, String idempotencyKey) {
        return productionService.replayByKey(farmId, idempotencyKey);
    }

    private void validateConsumerTypeAndSpecies(ConsumerType consumerType, String species) {
        if (consumerType == null || species == null || species.isBlank()) {
            return; // downstream validators handle null/blank
        }
        String s = species.trim().toUpperCase();

        boolean isPoultry = POULTRY_SPECIES.contains(s);
        boolean isFishery = FISHERY_SPECIES.contains(s);

        if (isPoultry && consumerType != ConsumerType.POULTRY) {
            throw new BusinessException(
                    "Species '" + species + "' is a poultry species and requires "
                            + "consumer type POULTRY (got " + consumerType + "). "
                            + "Change the consumer type to POULTRY, or pick a fishery "
                            + "species (e.g. TILAPIA, CATFISH).");
        }
        if (isFishery && consumerType != ConsumerType.FISHERY) {
            throw new BusinessException(
                    "Species '" + species + "' is a fishery species and requires "
                            + "consumer type FISHERY (got " + consumerType + "). "
                            + "Change the consumer type to FISHERY, or pick a poultry "
                            + "species (e.g. BROILER, LAYER).");
        }
    }

    private void prefillFromPond(DemandForecastRequest request, UUID farmId) {
        if (request.getPondId() == null) return;

        FisheryCohortPort.CohortSnapshot snapshot = cohortPort
                .pondCohort(farmId, request.getPondId())
                .orElseThrow(() -> new PondNotFoundException(
                        "Pond not found on this farm: " + request.getPondId()));

        if (request.getNumberOfHead() != null && request.getInitialWeightKg() != null) {
            return;
        }

        if (request.getNumberOfHead() == null) {
            if (snapshot.headcount() <= 0L) {
                throw new BusinessException(
                        "Pond '" + snapshot.pondName() + "' has no live stock — "
                                + "provide numberOfHead explicitly or stock the pond first");
            }
            request.setNumberOfHead(snapshot.headcount());
        }

        if (request.getInitialWeightKg() == null) {
            String species = request.getSpecies() == null ? "" : request.getSpecies();
            BigDecimal avgGrams = growthSamplePort
                    .latestAverageWeightGrams(farmId, snapshot.pondId(), species, LocalDate.now())
                    .orElse(null);
            if (avgGrams == null) {
                throw new BusinessException(
                        "No growth sample for species '" + species
                                + "' on pond '" + snapshot.pondName() + "' — "
                                + "provide initialWeightKg explicitly or record a sample first");
            }
            BigDecimal avgKg = avgGrams.divide(BigDecimal.valueOf(1000), 4, RoundingMode.HALF_UP);
            request.setInitialWeightKg(avgKg);
        }
    }

    private void prefillFromPoultryHouse(DemandForecastRequest request, UUID farmId) {
        UUID houseId = request.getHouseId();
        if (houseId == null) return;

        if (request.getConsumerType() != null
                && request.getConsumerType() != ConsumerType.POULTRY) {
            return;
        }

        FeedConsumerPort port = consumerPorts.stream()
                .filter(p -> p.consumerType() == ConsumerType.POULTRY)
                .findFirst()
                .orElseThrow(() -> new BusinessException(
                        "No POULTRY consumer port registered — cannot resolve house stock "
                                + "for house " + houseId));

        List<ConsumerSnapshot> cohorts = port.cohortSnapshots(farmId, houseId);

        boolean needHead = request.getNumberOfHead() == null;
        boolean needWeight = request.getInitialWeightKg() == null;
        if (cohorts.isEmpty() && (needHead || needWeight)) {
            throw new BusinessException(
                    "Poultry house " + houseId + " has no active batches — "
                            + "provide numberOfHead/initialWeightKg explicitly "
                            + "or stock the house first");
        }

        if (needHead) {
            long total = cohorts.stream().mapToLong(ConsumerSnapshot::headcount).sum();
            if (total <= 0L) {
                throw new BusinessException(
                        "Poultry house " + houseId + " cohorts have zero live head — "
                                + "cannot infer numberOfHead");
            }
            request.setNumberOfHead(total);
        }

        if (needWeight) {
            request.setInitialWeightKg(
                    averageInitialWeightKgFromCohorts(cohorts, houseId));
        }
    }

    private BigDecimal averageInitialWeightKgFromCohorts(List<ConsumerSnapshot> cohorts,
                                                         UUID houseId) {
        BigDecimal totalBiomassKg = BigDecimal.ZERO;
        long weightBase = 0L;
        for (ConsumerSnapshot c : cohorts) {
            if (c.biomassKg() == null || c.headcount() <= 0L) continue;
            totalBiomassKg = totalBiomassKg.add(c.biomassKg());
            weightBase += c.headcount();
        }
        if (weightBase == 0L) {
            throw new BusinessException(
                    "No biomass data for poultry house " + houseId
                            + " cohorts — provide initialWeightKg explicitly");
        }
        return totalBiomassKg.divide(
                BigDecimal.valueOf(weightBase), 4, RoundingMode.HALF_UP);
    }

    private UUID resolveOrAttachDefaultTemplate(UUID farmId,
                                                String species,
                                                UUID requestedTemplateId) {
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
        if (numberOfHead == null) {
            throw new BusinessException("Number of head is required");
        }
        if (numberOfHead > Integer.MAX_VALUE) {
            throw new BusinessException("Number of head must not exceed " + Integer.MAX_VALUE);
        }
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

    private void assertForecastNotReferenced(UUID forecastId, UUID farmId, String verb) {
        long batchCount = feedBatchRepository.countByForecastIdAndFarmId(forecastId, farmId);
        long formulationCount =
                formulationRepository.countByForecastIdAndFarmIdLive(forecastId, farmId);
        if (batchCount > 0 || formulationCount > 0) {
            throw new BusinessException(
                    "Cannot " + verb + " forecast: " + formulationCount
                            + " formulation(s) and " + batchCount
                            + " feed batch(es) reference it.");
        }
    }

    private List<DemandForecastStage> buildStages(UUID forecastId, DemandForecastResult result) {
        List<DemandForecastStage> stages = new ArrayList<>(result.stages().size());
        int idx = 0;
        for (GrowthStageResult stage : result.stages()) {
            stages.add(DemandForecastStage.builder()
                    .forecastId(forecastId)
                    .stageIndex(idx++)
                    .stageName(stage.stageName())
                    .startWeightKg(stage.startWeightKg())
                    .endWeightKg(stage.endWeightKg())
                    .daysInStage(stage.daysInStage())
                    .feedConsumedKg(stage.feedConsumedKg())
                    .dailyFeedRequirementKg(stage.dailyFeedRequirementKg())
                    .feedingTimesPerDay(stage.feedingTimesPerDay())
                    .build());
        }
        return stages;
    }

    private BigDecimal estimateAvailableFeedKg(UUID farmId) {
        FarmFeedStore store = feedStoreService.get(farmId);
        BigDecimal storeQty = store == null || store.getQuantityOnHandKg() == null
                ? BigDecimal.ZERO : store.getQuantityOnHandKg();
        BigDecimal lotQty = feedLotService.totalRemainingKg(farmId);
        return storeQty.max(lotQty);
    }
}