package com.agriva.feeding.service.impl;

import com.agriva.feeding.kafka.submission.FeedSubmissionEvent;
import com.agriva.feeding.kafka.submission.FeedSubmissionPublisher;
import com.agriva.feeding.kafka.submission.FeedSubmissionType;
import com.agriva.feeding.mapper.IngredientMapper;
import com.agriva.feeding.mapper.IngredientStockAdjustmentMapper;
import com.agriva.feeding.model.dto.request.AdjustIngredientStockRequest;
import com.agriva.feeding.model.dto.request.IngredientRequest;
import com.agriva.feeding.model.dto.request.IngredientStockReplenishRequest;
import com.agriva.feeding.model.dto.request.IngredientSubmissionPayload;
import com.agriva.feeding.model.dto.request.WriteOffIngredientStockRequest;
import com.agriva.feeding.model.dto.response.IngredientResponse;
import com.agriva.feeding.model.dto.response.IngredientStatsResponse;
import com.agriva.feeding.model.dto.response.IngredientStockAdjustmentResponse;
import com.agriva.feeding.model.entity.Ingredient;
import com.agriva.feeding.model.entity.IngredientStock;
import com.agriva.feeding.model.entity.IngredientStockAdjustment;
import com.agriva.feeding.model.entity.IngredientStockLot;
import com.agriva.feeding.model.entity.StagedFeedingIngredient;
import com.agriva.feeding.model.enums.IngredientStockMovementType;
import com.agriva.feeding.model.enums.IngredientUnit;
import com.agriva.feeding.model.enums.StockAdjustmentType;
import com.agriva.feeding.repository.IngredientRepository;
import com.agriva.feeding.repository.IngredientStockAdjustmentRepository;
import com.agriva.feeding.repository.IngredientStockRepository;
import com.agriva.feeding.repository.StagedFeedingIngredientRepository;
import com.agriva.feeding.service.IngredientService;
import com.agriva.feeding.service.IngredientStockLotService;
import com.agriva.feeding.utils.FeedExpenseHelper;
import com.agriva.feeding.utils.FeedJsonSerializer;
import com.agriva.feeding.utils.IngredientExcelParser;
import com.agriva.finance.api.FinancePostingPort;
import com.agriva.shared.currency.CurrencyConversionResult;
import com.agriva.shared.currency.CurrencyConversionService;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.ResourceNotFoundException;
import com.agriva.shared.models.dto.BatchStatusResponse;
import com.agriva.shared.models.dto.BatchUploadResponse;
import com.agriva.shared.models.enums.Currency;
import com.agriva.shared.utils.BatchParsedRow;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class IngredientServiceImpl implements IngredientService {

    private static final String ADJUST_LOT_PREFIX = "ADJUST-";

    private final IngredientRepository ingredientRepository;
    private final IngredientStockRepository stockRepository;
    private final IngredientStockAdjustmentRepository adjustmentRepo;
    private final StagedFeedingIngredientRepository stagedRepo;
    private final IngredientStockLotService ingredientStockLotService;
    private final IngredientMapper mapper;
    private final IngredientStockAdjustmentMapper adjustmentMapper;
    private final IngredientExcelParser excelParser;
    private final FeedSubmissionPublisher producer;
    private final FeedJsonSerializer jsonSerializer;
    private final FinancePostingPort financePostingPort;
    private final FeedExpenseHelper feedExpenseHelper;
    private final CurrencyConversionService currencyConversionService;

    private Currency resolveDisplayCurrency(UUID userId, Currency displayCurrency) {
        if (displayCurrency != null) return displayCurrency;
        if (userId != null) return currencyConversionService.getPreferredCurrency(userId);
        return Currency.XAF;
    }

    @Override
    @Transactional
    public IngredientResponse createIngredient(IngredientRequest request, UUID farmId, UUID userId) {
        if (ingredientRepository.existsByFarmIdAndNameLive(farmId, request.getName())) {
            throw new BusinessException("Ingredient with this name already exists");
        }

        Ingredient ingredient = Ingredient.builder()
                .farmId(farmId)
                .name(request.getName().trim())
                .unit(request.getUnit())
                .costPerUnit(request.getCostPerUnit())
                .currency(request.getCurrency())
                .supplier(request.getSupplier())
                .densityKgPerL(request.getDensityKgPerL())
                .crudeProteinPct(request.getCrudeProteinPct())
                .build();

        Ingredient saved = ingredientRepository.save(ingredient);
        log.info("Ingredient {} created for farm {} (name='{}', cp={}, by={})",
                saved.getId(), farmId, saved.getName(),
                saved.getCrudeProteinPct(), userId);

        Currency target = resolveDisplayCurrency(userId, null);
        return mapper.toResponse(saved, null, target);
    }

    @Override
    @Transactional
    public IngredientResponse createWithInitialStock(IngredientRequest request,
                                                     BigDecimal initialQuantity,
                                                     UUID farmId, UUID userId) {
        Optional<Ingredient> existing =
                ingredientRepository.findByFarmIdAndNameLive(farmId, request.getName());
        UUID ingredientId;

        if (existing.isPresent()) {
            Ingredient ing = existing.get();
            ingredientId = ing.getId();

            if (request.getUnit() != null && ing.getUnit() != request.getUnit()) {
                log.warn("Ingredient '{}' already exists on farm {} with unit {}. "
                                + "Bulk row requested unit {} — unit change is IGNORED here.",
                        request.getName(), farmId, ing.getUnit(), request.getUnit());
            }

            boolean changed = false;
            if (request.getCostPerUnit() != null
                    && !Objects.equals(request.getCostPerUnit(), ing.getCostPerUnit())) {
                ing.setCostPerUnit(request.getCostPerUnit());
                changed = true;
            }
            if (request.getCurrency() != null && request.getCurrency() != ing.getCurrency()) {
                ing.setCurrency(request.getCurrency());
                changed = true;
            }
            if (request.getSupplier() != null
                    && !Objects.equals(request.getSupplier(), ing.getSupplier())) {
                ing.setSupplier(request.getSupplier());
                changed = true;
            }
            if (request.getDensityKgPerL() != null
                    && !Objects.equals(request.getDensityKgPerL(), ing.getDensityKgPerL())) {
                ing.setDensityKgPerL(request.getDensityKgPerL());
                changed = true;
            }
            if (request.getCrudeProteinPct() != null
                    && !Objects.equals(request.getCrudeProteinPct(), ing.getCrudeProteinPct())) {
                ing.setCrudeProteinPct(request.getCrudeProteinPct());
                changed = true;
            }
            if (changed) {
                ingredientRepository.save(ing);
            }
        } else {
            IngredientResponse created = createIngredient(request, farmId, userId);
            ingredientId = created.getId();
        }

        if (initialQuantity != null && initialQuantity.signum() > 0) {
            IngredientStockReplenishRequest rep = new IngredientStockReplenishRequest();
            rep.setQuantity(initialQuantity);
            return replenishStock(ingredientId, rep, farmId, userId, null);
        }

        Ingredient ingredient = ingredientRepository.findByIdAndFarmIdLive(ingredientId, farmId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Ingredient not found after creation/merge"));
        IngredientStock stock = stockRepository
                .findByFarmIdAndIngredientId(farmId, ingredientId).orElse(null);
        Currency target = resolveDisplayCurrency(userId, null);
        return mapper.toResponse(ingredient, stock, target);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<IngredientResponse> listIngredients(UUID farmId, Pageable pageable, Currency displayCurrency) {
        Page<Ingredient> page = ingredientRepository.findByFarmIdLive(farmId, pageable);
        Currency target = displayCurrency != null ? displayCurrency : Currency.XAF;
        if (page.isEmpty()) {
            return page.map(i -> mapper.toResponse(i, null, target));
        }

        List<UUID> ids = page.map(Ingredient::getId).getContent();
        Map<UUID, IngredientStock> stockById = stockRepository
                .findAllByFarmIdAndIngredientIdIn(farmId, ids)
                .stream()
                .collect(Collectors.toMap(IngredientStock::getIngredientId, s -> s, (a, b) -> a));

        return page.map(i -> mapper.toResponse(i, stockById.get(i.getId()), target));
    }

    @Override
    @Transactional(readOnly = true)
    public List<UUID> listIngredientIds(UUID farmId) {
        return ingredientRepository.findAllByFarmIdLive(farmId).stream()
                .map(Ingredient::getId)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public IngredientResponse getIngredient(UUID id, UUID farmId, Currency displayCurrency) {
        Ingredient ingredient = loadIngredient(id, farmId);
        IngredientStock stock = stockRepository
                .findByFarmIdAndIngredientId(farmId, id).orElse(null);
        Currency target = displayCurrency != null ? displayCurrency : Currency.XAF;
        return mapper.toResponse(ingredient, stock, target);
    }

    @Override
    @Transactional
    public IngredientResponse updateIngredient(UUID id, IngredientRequest request,
                                               UUID farmId, UUID userId, Currency displayCurrency) {
        Ingredient ingredient = loadIngredient(id, farmId);

        if (!ingredient.getName().equalsIgnoreCase(request.getName().trim())
                && ingredientRepository.existsByFarmIdAndNameLive(farmId, request.getName())) {
            throw new BusinessException("Ingredient with this name already exists");
        }

        if (!ingredient.getUnit().equals(request.getUnit())) {
            IngredientStock existingStock = stockRepository
                    .findByFarmIdAndIngredientId(farmId, id).orElse(null);
            if (existingStock != null && existingStock.getQuantityOnHand() != null
                    && existingStock.getQuantityOnHand().signum() > 0) {
                throw new BusinessException(
                        "Cannot change unit while stock is non-zero. Zero the stock first.");
            }
        }

        ingredient.setName(request.getName().trim());
        ingredient.setUnit(request.getUnit());
        ingredient.setCostPerUnit(request.getCostPerUnit());
        ingredient.setCurrency(request.getCurrency());
        ingredient.setSupplier(request.getSupplier());
        ingredient.setDensityKgPerL(request.getDensityKgPerL());
        ingredient.setCrudeProteinPct(request.getCrudeProteinPct());

        Ingredient saved = ingredientRepository.save(ingredient);
        IngredientStock stock = stockRepository
                .findByFarmIdAndIngredientId(farmId, id).orElse(null);

        log.info("Ingredient {} updated for farm {} (by={})", id, farmId, userId);
        Currency target = resolveDisplayCurrency(userId, displayCurrency);
        return mapper.toResponse(saved, stock, target);
    }

    @Override
    @Transactional
    public IngredientResponse replenishStock(UUID id, IngredientStockReplenishRequest request,
                                             UUID farmId, UUID userId, Currency displayCurrency) {
        Ingredient ingredient = loadIngredient(id, farmId);

        if (request.getQuantity() == null
                || request.getQuantity().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Replenish quantity must be greater than zero");
        }

        IngredientStock stock = stockRepository
                .findByFarmIdAndIngredientIdForUpdate(farmId, id)
                .orElseGet(() -> IngredientStock.builder()
                        .farmId(farmId)
                        .ingredientId(id)
                        .unit(ingredient.getUnit())
                        .quantityOnHand(BigDecimal.ZERO)
                        .build());

        BigDecimal currentQty = stock.getQuantityOnHand() == null
                ? BigDecimal.ZERO : stock.getQuantityOnHand();
        BigDecimal newQty = currentQty.add(request.getQuantity());

        stock.setQuantityOnHand(newQty);
        stock.setLastReplenishedAt(LocalDateTime.now());
        IngredientStock saved = stockRepository.save(stock);

        IngredientStockLot lot = ingredientStockLotService.receiveLot(
                farmId,
                id,
                "ADHOC-" + UUID.randomUUID().toString().substring(0, 8),
                request.getQuantity(),
                ingredient.getUnit(),
                null,
                null,
                request.getSupplierOverride() != null
                        ? request.getSupplierOverride() : ingredient.getSupplier(),
                request.getUnitCostOverride() != null
                        ? request.getUnitCostOverride() : ingredient.getCostPerUnit(),
                "STOCK_REPLENISH",
                null,
                userId);

        if (request.isBookAsExpense()) {
            var cmd = feedExpenseHelper.buildIngredientPurchaseCommand(
                    ingredient, request, farmId, userId, lot.getId());
            var result = financePostingPort.postExpense(cmd);
            if (result.status() != com.agriva.finance.api.FinancePostingPort.PostingResult.Status.BOOKED
                    && result.status() != com.agriva.finance.api.FinancePostingPort.PostingResult.Status.ALREADY_BOOKED) {
                throw new BusinessException(
                        "Finance rejected ingredient purchase: " + result.status()
                                + " — ingredient receipt rolled back");
            }
            ingredientStockLotService.bindExpense(lot.getId(), result.id(), "BOOKED");
            log.info("Booked ingredient purchase expense {} ({} {} of '{}') by user {}",
                    result.id(), request.getQuantity(), ingredient.getUnit(),
                    ingredient.getName(), userId);
        }

        log.info("Replenished {} {} of ingredient {} for farm {} (new total {}, by={})",
                request.getQuantity(), ingredient.getUnit(), id, farmId, newQty, userId);

        Currency target = resolveDisplayCurrency(userId, displayCurrency);
        return mapper.toResponse(ingredient, saved, target);
    }

    @Override
    @Transactional
    public IngredientResponse adjustStock(UUID id, AdjustIngredientStockRequest request,
                                          UUID farmId, UUID userId, Currency displayCurrency) {
        Ingredient ingredient = loadIngredient(id, farmId);

        IngredientStock stock = stockRepository
                .findByFarmIdAndIngredientIdForUpdate(farmId, id)
                .orElseGet(() -> IngredientStock.builder()
                        .farmId(farmId)
                        .ingredientId(id)
                        .unit(ingredient.getUnit())
                        .quantityOnHand(BigDecimal.ZERO)
                        .build());

        assertVersionMatches(stock.getVersion(), request.getExpectedVersion());

        BigDecimal previous = stock.getQuantityOnHand() == null
                ? BigDecimal.ZERO : stock.getQuantityOnHand();
        BigDecimal target = request.getQuantityOnHand();
        BigDecimal delta = target.subtract(previous);

        stock.setQuantityOnHand(target);
        stock.setLastReplenishedAt(LocalDateTime.now());
        IngredientStock saved = stockRepository.save(stock);

        if (delta.signum() > 0) {
            ingredientStockLotService.receiveLot(
                    farmId,
                    id,
                    ADJUST_LOT_PREFIX + UUID.randomUUID().toString().substring(0, 8),
                    delta,
                    ingredient.getUnit(),
                    null,
                    null,
                    null,
                    ingredient.getCostPerUnit(),
                    IngredientStockMovementType.ADJUSTMENT_IN,
                    "STOCK_ADJUSTMENT",
                    null,
                    userId);
        } else if (delta.signum() < 0) {
            ingredientStockLotService.consumeFifo(
                    farmId,
                    id,
                    delta.abs(),
                    IngredientStockMovementType.ADJUSTMENT_OUT,
                    "STOCK_ADJUSTMENT",
                    null,
                    userId);
        }

        recordAdjustment(farmId, ingredient, previous, target,
                StockAdjustmentType.ABSOLUTE_SET, request.getReason(), userId);

        log.info("Ingredient {} stock SET {} -> {} {} on farm {} (reason='{}', by={})",
                id, previous, target, ingredient.getUnit(),
                farmId, request.getReason(), userId);

        Currency displayTarget = resolveDisplayCurrency(userId, displayCurrency);
        return mapper.toResponse(ingredient, saved, displayTarget);
    }

    @Override
    @Transactional
    public IngredientResponse writeOffStock(UUID id, WriteOffIngredientStockRequest request,
                                            UUID farmId, UUID userId, Currency displayCurrency) {
        Ingredient ingredient = loadIngredient(id, farmId);

        IngredientStock stock = stockRepository
                .findByFarmIdAndIngredientIdForUpdate(farmId, id)
                .orElseThrow(() -> new BusinessException(
                        "Cannot write off: ingredient '" + ingredient.getName()
                                + "' has no stock record on this farm"));

        assertVersionMatches(stock.getVersion(), request.getExpectedVersion());

        BigDecimal previous = stock.getQuantityOnHand() == null
                ? BigDecimal.ZERO : stock.getQuantityOnHand();
        if (previous.compareTo(request.getQuantity()) < 0) {
            throw new BusinessException(
                    "Cannot write off " + request.getQuantity() + " " + ingredient.getUnit()
                            + " — only " + previous + " " + ingredient.getUnit()
                            + " on hand for ingredient '" + ingredient.getName() + "'");
        }
        BigDecimal target = previous.subtract(request.getQuantity());

        stock.setQuantityOnHand(target);
        IngredientStock saved = stockRepository.save(stock);

        ingredientStockLotService.consumeFifo(
                farmId,
                id,
                request.getQuantity(),
                IngredientStockMovementType.WASTE,
                "STOCK_WRITEOFF",
                null,
                userId);

        recordAdjustment(farmId, ingredient, previous, target,
                StockAdjustmentType.WRITEOFF, request.getReason(), userId);

        log.info("Ingredient {} stock WRITE-OFF {} -> {} {} on farm {} (reason='{}', by={})",
                id, previous, target, ingredient.getUnit(),
                farmId, request.getReason(), userId);

        Currency displayTarget = resolveDisplayCurrency(userId, displayCurrency);
        return mapper.toResponse(ingredient, saved, displayTarget);
    }

    @Override
    @Transactional
    public void softDelete(UUID id, UUID farmId) {
        Ingredient ingredient = loadIngredient(id, farmId);

        IngredientStock stock = stockRepository.findByFarmIdAndIngredientId(farmId, id).orElse(null);
        if (stock != null && stock.getQuantityOnHand() != null
                && stock.getQuantityOnHand().signum() > 0) {
            throw new BusinessException(
                    "Cannot delete ingredient '" + ingredient.getName() + "' with existing stock ("
                            + stock.getQuantityOnHand() + " " + ingredient.getUnit() + "). "
                            + "Please deplete or write off the stock first.");
        }

        ingredient.setDeletedAt(LocalDateTime.now());
        ingredientRepository.save(ingredient);
        log.info("Soft-deleted ingredient {} from farm {}", id, farmId);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<IngredientStockAdjustmentResponse> listStockAdjustments(
            UUID id, UUID farmId, Pageable pageable) {
        loadIngredient(id, farmId);
        return adjustmentRepo
                .findByFarmIdAndIngredientIdOrderByPerformedAtDesc(farmId, id, pageable)
                .map(adjustmentMapper::toResponse);
    }

    @Override
    public BatchUploadResponse bulkUpload(MultipartFile file, UUID farmId,
                                          UUID userId, String email) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Excel file is required");
        }

        List<BatchParsedRow<IngredientSubmissionPayload>> rows;
        try {
            rows = excelParser.parse(file.getInputStream());
        } catch (Exception e) {
            throw new IllegalArgumentException(
                    "Failed to read Excel file: " + e.getMessage(), e);
        }

        UUID batchId = UUID.randomUUID();
        BatchUploadResponse response = new BatchUploadResponse();
        response.setBatchId(batchId);
        response.setTotalRows(rows.size());

        for (BatchParsedRow<IngredientSubmissionPayload> row : rows) {
            if (row.isError()) {
                response.setFailed(response.getFailed() + 1);
                response.getResults().add(new BatchUploadResponse.RowResult(
                        row.rowNumber(), null, "FAILED", row.error()));
                continue;
            }

            UUID submissionId = UUID.randomUUID();
            try {
                String payloadJson = jsonSerializer.serializeOrThrow(
                        row.request(), "Failed to serialize ingredient payload");
                producer.publish(new FeedSubmissionEvent(
                        FeedSubmissionType.INGREDIENT,
                        submissionId,
                        farmId,
                        userId,
                        email,
                        payloadJson,
                        LocalDateTime.now(),
                        batchId,
                        row.rowNumber()));

                response.setQueued(response.getQueued() + 1);
                response.getResults().add(new BatchUploadResponse.RowResult(
                        row.rowNumber(), submissionId, "QUEUED", null));
            } catch (Exception e) {
                response.setFailed(response.getFailed() + 1);
                response.getResults().add(new BatchUploadResponse.RowResult(
                        row.rowNumber(), null, "FAILED", e.getMessage()));
            }
        }

        log.info("Bulk ingredient upload {} for farm {}: total={}, queued={}, failed={}",
                batchId, farmId, response.getTotalRows(),
                response.getQueued(), response.getFailed());

        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public BatchStatusResponse bulkStatus(UUID batchId, UUID farmId) {
        List<StagedFeedingIngredient> staged =
                stagedRepo.findByFarmIdAndBatchIdOrderByRowNumberAsc(farmId, batchId);

        if (staged.isEmpty()) {
            throw new ResourceNotFoundException("Batch not found: " + batchId);
        }

        int pending = 0, moved = 0, failed = 0;
        List<BatchStatusResponse.FailedRow> failedRows = new ArrayList<>();

        for (StagedFeedingIngredient s : staged) {
            switch (s.getStatus()) {
                case PENDING, RETRYING -> pending++;
                case MOVED -> moved++;
                case FAILED -> {
                    failed++;
                    failedRows.add(new BatchStatusResponse.FailedRow(
                            s.getRowNumber(), s.getId(), s.getValidationErrors()));
                }
            }
        }

        return BatchStatusResponse.builder()
                .batchId(batchId)
                .total(staged.size())
                .pending(pending)
                .moved(moved)
                .failed(failed)
                .failedRows(failedRows.isEmpty() ? null : failedRows)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public IngredientStatsResponse getStats(UUID farmId, Currency displayCurrency) {
        long totalIngredients = ingredientRepository.countLiveByFarmId(farmId);
        BigDecimal totalStockKg = stockRepository
                .sumQuantityByFarmIdAndUnit(farmId, IngredientUnit.KG);
        BigDecimal currentStockValue = stockRepository.sumStockValueByFarmId(farmId);

        String currencyCode = ingredientRepository.findDistinctCurrenciesByFarmIdLive(farmId)
                .stream()
                .findFirst()
                .map(Enum::name)
                .orElse(null);

        Currency sourceCurrency = currencyCode != null
                ? Currency.fromCode(currencyCode).orElse(Currency.XAF)
                : Currency.XAF;
        Currency target = displayCurrency != null ? displayCurrency : sourceCurrency;

        BigDecimal stockValue = currentStockValue != null ? currentStockValue : BigDecimal.ZERO;
        CurrencyConversionResult conv = currencyConversionService.convert(
                stockValue, sourceCurrency, target);

        return IngredientStatsResponse.builder()
                .totalIngredients(totalIngredients)
                .totalStockKg(round(totalStockKg))
                .currentStockValue(round(currentStockValue))
                .currency(currencyCode)
                .displayCurrency(target.name())
                .convertedCurrentStockValue(conv.convertedAmount())
                .exchangeRate(conv.exchangeRate())
                .exchangeRateDate(conv.exchangeRateDate())
                .conversionAvailable(conv.conversionAvailable())
                .build();
    }

    private static void assertVersionMatches(Long actual, Long expected) {
        if (expected != null && !expected.equals(actual)) {
            throw new BusinessException(
                    "The stock was modified by someone else (expected version "
                            + expected + ", current " + actual + "). Reload and try again.");
        }
    }

    private void recordAdjustment(UUID farmId, Ingredient ingredient,
                                  BigDecimal previous, BigDecimal target,
                                  StockAdjustmentType type, String reason, UUID userId) {
        adjustmentRepo.save(IngredientStockAdjustment.builder()
                .farmId(farmId)
                .ingredientId(ingredient.getId())
                .previousQuantity(previous)
                .newQuantity(target)
                .delta(target.subtract(previous))
                .unit(ingredient.getUnit())
                .reason(reason)
                .adjustmentType(type)
                .performedByUserId(userId)
                .build());
    }

    private static BigDecimal round(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v.setScale(4, RoundingMode.HALF_UP);
    }

    private Ingredient loadIngredient(UUID id, UUID farmId) {
        return ingredientRepository.findByIdAndFarmIdLive(id, farmId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Ingredient not found with ID: " + id));
    }
}