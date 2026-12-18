package com.agriva.feeding.service.impl;

import com.agriva.feeding.calculator.FormulationMode;
import com.agriva.feeding.calculator.SpeciesKey;
import com.agriva.feeding.config.FeedingProperties;
import com.agriva.feeding.mapper.FeedBatchMapper;
import com.agriva.feeding.mapper.FormulationMapper;
import com.agriva.feeding.model.dto.request.FormulationRequest;
import com.agriva.feeding.model.dto.request.ProduceFeedFromAiForecastRequest;
import com.agriva.feeding.model.dto.request.ProduceFeedFromForecastRequest;
import com.agriva.feeding.model.dto.request.ProductionRequest;
import com.agriva.feeding.model.dto.response.*;
import com.agriva.feeding.model.entity.*;
import com.agriva.feeding.repository.*;
import com.agriva.feeding.service.FeedLotService;
import com.agriva.feeding.service.FeedStoreService;
import com.agriva.feeding.service.FormulationService;
import com.agriva.feeding.service.IngredientStockLotService;
import com.agriva.feeding.service.ProductionService;
import com.agriva.shared.currency.CurrencyConversionService;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.IdempotencyKeyCollisionException;
import com.agriva.shared.exception.InsufficientIngredientQuantityException;
import com.agriva.shared.exception.ResourceNotFoundException;
import com.agriva.shared.models.enums.Currency;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProductionServiceImpl implements ProductionService {

    private static final int SCALE_CALC = 8;
    private static final int SCALE_QTY = 4;
    private static final DateTimeFormatter AUTO_NAME_TS =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final FormulationRepository formulationRepository;
    private final FormulationLineRepository formulationLineRepository;
    private final IngredientRepository ingredientRepository;
    private final IngredientStockRepository stockRepository;
    private final FeedBatchRepository feedBatchRepository;
    private final DemandForecastRepository demandForecastRepository;
    private final FormulationTemplateRepository templateRepository;
    private final FeedStoreService feedStoreService;
    private final IngredientStockLotService ingredientStockLotService;
    private final FeedLotService feedLotService;
    private final FormulationService formulationService;
    private final FeedBatchMapper feedBatchMapper;
    private final FormulationMapper formulationMapper;
    private final FeedingProperties feedingProperties;
    private final CurrencyConversionService currencyConversionService;

    private Currency resolveDisplayCurrency(UUID userId, Currency displayCurrency) {
        if (displayCurrency != null) return displayCurrency;
        if (userId != null) return currencyConversionService.getPreferredCurrency(userId);
        return Currency.XAF;
    }

    @Override
    @Transactional
    public FeedBatchResponse produce(ProductionRequest req, UUID farmId, UUID userId) {
        if (req.getProducedKg() == null || req.getProducedKg().signum() <= 0) {
            throw new BusinessException("producedKg must be positive");
        }
        if (req.getProductionDate() == null || req.getProductionDate().isAfter(LocalDate.now())) {
            throw new BusinessException("productionDate cannot be in the future");
        }
        if (req.getForecastId() != null) {
            demandForecastRepository.findByIdAndFarmIdLive(req.getForecastId(), farmId)
                    .orElseThrow(() -> new BusinessException(
                            "Forecast not found or not accessible on this farm: "
                                    + req.getForecastId()));
        }

        Formulation formulation = formulationRepository
                .findByIdAndFarmIdLive(req.getFormulationId(), farmId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Formulation not found with ID: " + req.getFormulationId()));

        List<FormulationLine> lines = formulationLineRepository
                .findByFormulationIdOrderByPercentageDesc(formulation.getId());
        if (lines.isEmpty()) {
            throw new BusinessException("Formulation has no lines; cannot produce");
        }

        BigDecimal baseTotal = formulation.getTotalKg();
        if (baseTotal == null || baseTotal.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(
                    "Formulation totalKg must be positive; cannot compute production scale");
        }
        BigDecimal producedKg = req.getProducedKg();
        BigDecimal scaleFactor = producedKg.divide(baseTotal, SCALE_CALC, RoundingMode.HALF_UP);

        Map<UUID, BigDecimal> requiredByIngredient = new LinkedHashMap<>();
        Map<UUID, String> nameById = new HashMap<>();
        for (FormulationLine line : lines) {
            BigDecimal required = line.getQuantityInStockUnit()
                    .multiply(scaleFactor)
                    .setScale(SCALE_QTY, RoundingMode.HALF_UP);
            requiredByIngredient.merge(line.getIngredientId(), required, BigDecimal::add);
            nameById.put(line.getIngredientId(), line.getIngredientName());
        }

        List<UUID> allIngredientIds = requiredByIngredient.keySet().stream().toList();
        Map<UUID, String> unitById = ingredientRepository
                .findAllById(allIngredientIds).stream()
                .collect(Collectors.toMap(
                        Ingredient::getId,
                        i -> i.getUnit() == null ? "KG" : i.getUnit().name(),
                        (a, b) -> a));

        List<UUID> sortedIds = requiredByIngredient.keySet().stream().sorted().toList();
        List<IngredientStock> lockedStocks = stockRepository.findAllForUpdate(farmId, sortedIds);
        Map<UUID, IngredientStock> stockById = lockedStocks.stream()
                .collect(Collectors.toMap(IngredientStock::getIngredientId, s -> s));

        for (UUID id : sortedIds) {
            BigDecimal required = requiredByIngredient.get(id);
            IngredientStock stock = stockById.get(id);
            BigDecimal available = stock == null || stock.getQuantityOnHand() == null
                    ? BigDecimal.ZERO : stock.getQuantityOnHand();
            if (available.compareTo(required) < 0) {
                String unit = unitById.getOrDefault(id, "KG");
                throw new InsufficientIngredientQuantityException(
                        nameById.get(id), required, available, unit);
            }
        }

        int bagSizeKg = feedingProperties.getDefaultBagSizeKg();
        if (bagSizeKg <= 0) {
            throw new BusinessException(
                    "agriva.feeding.default-bag-size-kg must be > 0 (current: " + bagSizeKg + ")");
        }
        BigDecimal bagSize = BigDecimal.valueOf(bagSizeKg);
        long numberOfBagsLong = producedKg.divideToIntegralValue(bagSize).longValue();
        if (numberOfBagsLong > Integer.MAX_VALUE) {
            throw new BusinessException("Produced quantity exceeds maximum bag count limit");
        }
        int numberOfBags = (int) numberOfBagsLong;
        BigDecimal bulkRemainder = producedKg.subtract(
                bagSize.multiply(BigDecimal.valueOf(numberOfBags)));

        BigDecimal totalCost = BigDecimal.ZERO;
        for (FormulationLine line : lines) {
            BigDecimal qty = requiredByIngredient.get(line.getIngredientId());
            if (qty != null && line.getUnitCost() != null) {
                totalCost = totalCost.add(line.getUnitCost().multiply(qty));
            }
        }
        totalCost = totalCost.setScale(SCALE_QTY, RoundingMode.HALF_UP);

        String normalizedKey = (req.getIdempotencyKey() != null
                && !req.getIdempotencyKey().isBlank())
                ? req.getIdempotencyKey()
                : null;

        FeedBatch batch = FeedBatch.builder()
                .farmId(farmId)
                .formulationId(formulation.getId())
                .forecastId(req.getForecastId())
                .formulationName(formulation.getName())
                .producedKg(producedKg)
                .bagSizeKg(bagSize)
                .numberOfBags(numberOfBags)
                .bulkRemainderKg(bulkRemainder)
                .costTotal(totalCost)
                .productionDate(req.getProductionDate())
                .notes(req.getNotes())
                .createdByUserId(userId)
                .idempotencyKey(normalizedKey)
                .build();

        FeedBatch persisted = (normalizedKey != null)
                ? feedBatchRepository.saveAndFlush(batch)
                : feedBatchRepository.save(batch);

        for (UUID id : sortedIds) {
            IngredientStock stock = stockById.get(id);
            BigDecimal required = requiredByIngredient.get(id);
            stock.setQuantityOnHand(stock.getQuantityOnHand().subtract(required));
            stockRepository.save(stock);

            ingredientStockLotService.consumeFifo(
                    farmId, id, required, "FEED_PRODUCTION", persisted.getId(), userId);
        }

        FeedBatch lot = feedLotService.registerReceipt(
                farmId, persisted, producedKg, req.getExpiryDate(), userId);

        FarmFeedStore store = feedStoreService.getOrCreateForUpdate(farmId);
        BigDecimal newBalance = store.getQuantityOnHandKg().add(producedKg);
        store.setQuantityOnHandKg(newBalance);
        feedStoreService.save(store);

        log.info("Produced {} kg from formulation {} (forecast={}): batch {} lot {} — "
                        + "farm store now {} kg",
                producedKg, formulation.getId(), req.getForecastId(),
                lot.getId(), lot.getLotCode(), newBalance);

        Currency target = resolveDisplayCurrency(userId, null);
        return feedBatchMapper.toResponse(lot, target);
    }

    @Override
    @Transactional
    public ProduceFeedFromAiForecastResponse produceFromAiForecast(
            FeedFormulationForecast forecast,
            List<FeedFormulationForecastLine> aiLines,
            ProduceFeedFromAiForecastRequest request,
            UUID farmId,
            UUID userId,
            String idempotencyKey) {

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            var existing = feedBatchRepository.findByIdempotencyKeyAndFarmId(idempotencyKey, farmId);
            if (existing.isPresent()) {
                return replayAi(existing.get(), farmId);
            }
        }

        BigDecimal formulatedTotal = aiLines.stream()
                .map(l -> l.getCalculatedQuantityKg() == null ? BigDecimal.ZERO : l.getCalculatedQuantityKg())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (formulatedTotal.signum() <= 0) {
            throw new BusinessException("AI forecast has no quantities — cannot produce");
        }

        BigDecimal producedKg = request.getProducedKg() != null && request.getProducedKg().signum() > 0
                ? request.getProducedKg() : formulatedTotal;

        FormulationRequest formReq = new FormulationRequest();
        formReq.setName(request.getFormulationName() != null && !request.getFormulationName().isBlank()
                ? request.getFormulationName().trim()
                : (forecast.getFormulationName() != null
                   ? forecast.getFormulationName()
                   : autoFormulationNameFromAi(forecast)));
        formReq.setTargetSpecies(forecast.getSpecies());
        formReq.setMode(FormulationMode.CUSTOM);
        formReq.setTargetQuantityKg(formulatedTotal);
        formReq.setTargetCpValue(forecast.getTargetCpValue());
        formReq.setConsumerType(forecast.getConsumerType());
        formReq.setProductionType(forecast.getProductionType());
        formReq.setGrowthStage(forecast.getGrowthStage());
        formReq.setFormulaTemplateId(null);
        formReq.setForecastId(null);
        formReq.setLines(aiLines.stream()
                .map(l -> {
                    FormulationRequest.Line reqLine = new FormulationRequest.Line();
                    reqLine.setIngredientId(l.getIngredientId());
                    reqLine.setQuantityKg(l.getCalculatedQuantityKg());
                    return reqLine;
                })
                .collect(Collectors.toList()));

        FormulationResponse formulationResp = formulationService.createFormulation(
                formReq, farmId, userId);

        LocalDate productionDate = request.getProductionDate() != null
                ? request.getProductionDate() : LocalDate.now();

        ProductionRequest prodReq = new ProductionRequest();
        prodReq.setFormulationId(formulationResp.getId());
        prodReq.setProducedKg(producedKg);
        prodReq.setProductionDate(productionDate);
        prodReq.setNotes(request.getNotes());
        prodReq.setIdempotencyKey(
                (idempotencyKey != null && !idempotencyKey.isBlank()) ? idempotencyKey : null);

        FeedBatchResponse batchResp = produce(prodReq, farmId, userId);

        log.info("Produce-from-AI success: aiForecast={} formulation={} batch={} producedKg={}",
                forecast.getId(), formulationResp.getId(), batchResp.getId(), producedKg);

        return ProduceFeedFromAiForecastResponse.builder()
                .formulation(formulationResp)
                .feedBatch(batchResp)
                .replayed(false)
                .build();
    }

    private ProduceFeedFromAiForecastResponse replayAi(FeedBatch batch, UUID farmId) {
        Currency target = resolveDisplayCurrency(batch.getCreatedByUserId(), null);
        Formulation formulation = formulationRepository
                .findByIdAndFarmIdLive(batch.getFormulationId(), farmId)
                .orElseThrow(() -> new IllegalStateException(
                        "Replay: batch " + batch.getId() + " references missing formulation"));
        List<FormulationLine> lines = formulationLineRepository
                .findByFormulationIdOrderByPercentageDesc(formulation.getId());
        return ProduceFeedFromAiForecastResponse.builder()
                .formulation(formulationMapper.toResponse(formulation, lines, target))
                .feedBatch(feedBatchMapper.toResponse(batch, target))
                .replayed(true)
                .build();
    }

    private String autoFormulationNameFromAi(FeedFormulationForecast forecast) {
        String ts = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        String shortId = forecast.getId().toString().substring(0, 8);
        return forecast.getSpecies() + " AI " + shortId + "-" + ts;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<FeedBatchResponse> listBatches(UUID farmId, Pageable pageable, Currency displayCurrency) {
        Currency target = displayCurrency != null ? displayCurrency : Currency.XAF;
        return feedBatchRepository.findByFarmId(farmId, pageable)
                .map(b -> feedBatchMapper.toResponse(b, target));
    }

    @Override
    @Transactional(readOnly = true)
    public FarmStoreResponse getStore(UUID farmId) {
        FarmFeedStore store = feedStoreService.get(farmId);
        return feedBatchMapper.toStoreResponse(
                farmId, store, feedingProperties.getDefaultBagSizeKg());
    }

    @Override
    @Transactional
    public ProduceFeedFromForecastResponse produceFromForecast(
            UUID forecastId,
            ProduceFeedFromForecastRequest request,
            UUID farmId,
            UUID userId,
            String idempotencyKey) {

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            var existing = feedBatchRepository.findByIdempotencyKeyAndFarmId(
                    idempotencyKey, farmId);
            if (existing.isPresent()) {
                log.info("Produce-feed replayed for key {} — returning existing batch {}",
                        idempotencyKey, existing.get().getId());
                return replay(existing.get(), farmId);
            }
        }

        DemandForecast forecast = demandForecastRepository
                .findByIdAndFarmIdLiveForUpdate(forecastId, farmId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Forecast not found with ID: " + forecastId));

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            var existing = feedBatchRepository.findByIdempotencyKeyAndFarmId(
                    idempotencyKey, farmId);
            if (existing.isPresent()) {
                log.info("Produce-feed replayed for key {} after lock — batch {}",
                        idempotencyKey, existing.get().getId());
                return replay(existing.get(), farmId);
            }
        }

        UUID templateId = resolveTemplateIdForProduce(forecast, farmId);

        String formulationName = (request.getFormulationName() != null
                && !request.getFormulationName().isBlank())
                ? request.getFormulationName().trim()
                : autoFormulationName(forecast);

        FormulationRequest formReq = new FormulationRequest();
        formReq.setName(formulationName);
        formReq.setTargetSpecies(forecast.getSpecies());
        formReq.setMode(FormulationMode.ALGORITHM);
        formReq.setTargetQuantityKg(request.getProducedKg());
        formReq.setTargetCpValue(forecast.getTargetCpValue());
        formReq.setFormulaTemplateId(templateId);
        formReq.setForecastId(forecastId);
        formReq.setConsumerType(forecast.getConsumerType());
        formReq.setProductionType(forecast.getProductionType());
        formReq.setGrowthStage(forecast.getGrowthStage());

        FormulationResponse formulationResp =
                formulationService.createFormulation(formReq, farmId, userId);

        LocalDate productionDate = request.getProductionDate() != null
                ? request.getProductionDate() : LocalDate.now();

        ProductionRequest prodReq = new ProductionRequest();
        prodReq.setFormulationId(formulationResp.getId());
        prodReq.setProducedKg(request.getProducedKg());
        prodReq.setProductionDate(productionDate);
        prodReq.setForecastId(forecastId);
        prodReq.setIdempotencyKey(
                (idempotencyKey != null && !idempotencyKey.isBlank())
                        ? idempotencyKey : null);
        prodReq.setNotes(request.getNotes());

        FeedBatchResponse batchResp;
        try {
            batchResp = produce(prodReq, farmId, userId);
        } catch (DataIntegrityViolationException e) {
            if (idempotencyKey != null && !idempotencyKey.isBlank()
                    && isIdempotencyKeyViolation(e)) {
                log.info("Idempotency-Key {} race — transaction will roll back, "
                        + "controller will replay", idempotencyKey);
                throw new IdempotencyKeyCollisionException(idempotencyKey);
            }
            throw e;
        }

        log.info("Produce-from-forecast success: forecast={} formulation={} batch={} "
                        + "produced={}kg by user {}",
                forecastId, formulationResp.getId(), batchResp.getId(),
                request.getProducedKg(), userId);

        return ProduceFeedFromForecastResponse.builder()
                .formulation(formulationResp)
                .feedBatch(batchResp)
                .replayed(false)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ProduceFeedFromForecastResponse replayByKey(UUID farmId, String idempotencyKey) {
        FeedBatch batch = feedBatchRepository.findByIdempotencyKeyAndFarmId(idempotencyKey, farmId)
                .orElseThrow(() -> new IllegalStateException(
                        "Replay requested for key " + idempotencyKey
                                + " but no batch exists on farm " + farmId));
        return replay(batch, farmId);
    }

    private ProduceFeedFromForecastResponse replay(FeedBatch batch, UUID farmId) {
        Currency target = resolveDisplayCurrency(batch.getCreatedByUserId(), null);
        Formulation formulation = formulationRepository
                .findByIdAndFarmIdLive(batch.getFormulationId(), farmId)
                .orElseThrow(() -> new IllegalStateException(
                        "Idempotent replay: batch " + batch.getId()
                                + " references formulation " + batch.getFormulationId()
                                + " that is not found on farm " + farmId));

        List<FormulationLine> lines = formulationLineRepository
                .findByFormulationIdOrderByPercentageDesc(formulation.getId());

        return ProduceFeedFromForecastResponse.builder()
                .formulation(formulationMapper.toResponse(formulation, lines, target))
                .feedBatch(feedBatchMapper.toResponse(batch, target))
                .replayed(true)
                .build();
    }

    private UUID resolveTemplateIdForProduce(DemandForecast forecast, UUID farmId) {
        if (forecast.getFormulaTemplateId() != null) {
            templateRepository
                    .findByIdOrSystemForFarm(forecast.getFormulaTemplateId(), farmId)
                    .orElseThrow(() -> new BusinessException(
                            "Forecast references template " + forecast.getFormulaTemplateId()
                                    + " which no longer exists or is not accessible on this farm"));
            return forecast.getFormulaTemplateId();
        }

        String expectedName = SpeciesKey.defaultTemplateNameFor(forecast.getSpecies());

        return templateRepository.findSystemTemplatesLive().stream()
                .filter(t -> expectedName.equals(t.getName()))
                .findFirst()
                .map(FormulationTemplate::getId)
                .orElseThrow(() -> new BusinessException(
                        "Forecast has no formulaTemplateId and no default template '"
                                + expectedName + "' is seeded. Set formulaTemplateId on "
                                + "the forecast first (PUT /forecasts/{id})."));
    }

    private String autoFormulationName(DemandForecast forecast) {
        String shortId = forecast.getId().toString().substring(0, 8);
        String ts = LocalDateTime.now().format(AUTO_NAME_TS);
        String unique = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        return forecast.getSpecies() + " Feed " + shortId + "-" + ts + "-" + unique;
    }

    private static boolean isIdempotencyKeyViolation(DataIntegrityViolationException e) {
        String msg = e.getMostSpecificCause().getMessage();
        return msg != null && msg.contains("ux_feed_batch_idempotency");
    }
}