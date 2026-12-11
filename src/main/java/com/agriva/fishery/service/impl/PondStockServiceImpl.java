package com.agriva.fishery.service.impl;

import com.agriva.finance.api.FinancePostingPort;
import com.agriva.fishery.mapper.FisheryOpsMapper;
import com.agriva.fishery.mapper.PondMapper;
import com.agriva.fishery.model.dto.request.*;
import com.agriva.fishery.model.dto.response.*;
import com.agriva.fishery.model.entity.Harvest;
import com.agriva.fishery.model.entity.HarvestPayment;
import com.agriva.fishery.model.entity.Pond;
import com.agriva.fishery.model.entity.PondStock;
import com.agriva.fishery.model.entity.PondStockMovement;
import com.agriva.fishery.model.enums.StockMovementType;
import com.agriva.fishery.repository.*;
import com.agriva.fishery.service.*;
import com.agriva.fishery.util.FishStageResolver;
import com.agriva.fishery.util.FisheryCsvExporter;
import com.agriva.fishery.util.FisheryPersonnelResolver;
import com.agriva.fishery.util.FisheryTextUtils;
import com.agriva.fishery.util.PondLoader;
import com.agriva.fishery.util.SpeciesNormalizer;
import com.agriva.fishery.util.StockCalculator;
import com.agriva.fishery.util.StockValidator;
import com.agriva.shared.exception.*;
import com.agriva.shared.models.enums.Currency;
import com.agriva.shared.utils.FarmClock;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.PrintWriter;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PondStockServiceImpl implements PondStockService {

    private final PondRepository pondRepository;
    private final PondStockRepository stockRepository;
    private final GrowthSampleRepository growthSampleRepository;
    private final FisheryHarvestRepository harvestRepository;
    private final HarvestPaymentRepository paymentRepository;
    private final PondStockMovementRepository movementRepository;
    private final UnifiedWithdrawalService unifiedWithdrawalService;
    private final FisheryBatchService batchService;
    private final FishStageResolver stageResolver;
    private final PondMapper pondMapper;
    private final FisheryOpsMapper fisheryOpsMapper;
    private final FisheryPersonnelResolver personnelResolver;
    private final FarmClock farmClock;
    private final FcrService fcrService;
    private final FinancePostingPort financePostingPort;
    private final CostBookingService costBookingService;
    private final StockLedgerService stockLedger;

    @Override
    @Transactional
    public StockUpsertResult addStock(UUID pondId, PondStockRequest request,
                                      UUID farmId, UUID userId) {
        Pond pond = PondLoader.loadActive(pondRepository, pondId, farmId);
        String species = SpeciesNormalizer.normalize(request.getSpecies());
        if (species == null) throw new BusinessException("Species is required");

        long incomingQty = request.getQuantity() == null ? 0L : request.getQuantity();
        if (incomingQty <= 0L) throw new BusinessException("Quantity must be greater than zero");

        LocalDate today = farmClock.today(farmId);
        LocalDate eventDate = request.getStockedAt() != null ? request.getStockedAt() : today;
        StockValidator.validateNotFuture(eventDate, today, "Stocking date");

        Optional<PondStock> existing = stockRepository
                .findByPondIdAndSpeciesForUpdate(pond.getId(), species);
        PondStock saved;

        if (existing.isPresent()) {
            PondStock stock = existing.get();
            long previousQty = stock.getQuantity() == null ? 0L : stock.getQuantity();
            long mergedQty = previousQty + incomingQty;
            BigDecimal mergedAvg = StockCalculator.weightedAverage(
                    stock.getAverageWeightG(), previousQty,
                    request.getAverageWeightG(), incomingQty);

            stock.setQuantity(mergedQty);
            stock.setAverageWeightG(mergedAvg);
            if (request.getStage() != null) stock.setStage(request.getStage());
            if (request.getStockedAt() != null
                    && (stock.getStockedAt() == null
                    || request.getStockedAt().isBefore(stock.getStockedAt()))) {
                stock.setStockedAt(request.getStockedAt());
            }
            saved = stockRepository.save(stock);

            stockLedger.record(pond, saved.getSpecies(), StockMovementType.STOCKING,
                    incomingQty, request.getAverageWeightG(), null, eventDate,
                    "Restock", userId, null, null);
            batchService.createBatch(farmId, pondId, species, incomingQty, eventDate);
            log.info("Merged stocking of {} {} into pond {} (was {}, now {})",
                    incomingQty, saved.getSpecies(), pondId, previousQty, mergedQty);
        } else {
            PondStock fresh = PondStock.builder()
                    .pondId(pond.getId()).species(species).quantity(incomingQty)
                    .averageWeightG(request.getAverageWeightG()).stage(request.getStage())
                    .stockedAt(eventDate).build();
            saved = stockRepository.save(fresh);

            stockLedger.record(pond, saved.getSpecies(), StockMovementType.STOCKING,
                    incomingQty, request.getAverageWeightG(), null, eventDate,
                    "Initial stocking", userId, null, null);
            batchService.createBatch(farmId, pondId, species, incomingQty, eventDate);
        }

        if (request.getCost() != null && request.getCost().getAmount() != null) {
            costBookingService.createOrUpdate(farmId, pondId, "LIVESTOCK_PURCHASE",
                    saved.getId(), request.getCost().getAmount(),
                    request.getCost().getCurrency());
        }

        return new StockUpsertResult(pondMapper.toStockResponse(saved), existing.isEmpty());
    }

    @Override
    @Transactional
    public Harvest harvest(UUID pondId, HarvestRequest request, UUID farmId, UUID userId) {
        Pond pond = PondLoader.loadActive(pondRepository, pondId, farmId);
        String species = SpeciesNormalizer.normalize(request.getSpecies());
        if (species == null) throw new BusinessException("Species is required");
        if (request.getQuantity() == null || request.getQuantity() <= 0L) {
            throw new BusinessException("Quantity must be greater than zero");
        }

        PondStock stock = stockRepository.findByPondIdAndSpeciesForUpdate(pondId, species)
                .orElseThrow(() -> new BusinessException(
                        "No stock for species '" + species + "' in pond " + pondId));

        LocalDate today = farmClock.today(farmId);
        LocalDate harvestedAt = request.getHarvestedAt() != null
                ? request.getHarvestedAt() : today;
        StockValidator.validateNotFuture(harvestedAt, today, "Harvest date");
        StockValidator.validateEventDate(stock, harvestedAt, "Harvest date");

        LocalDate withdrawalEndsOn = unifiedWithdrawalService
                .activeWithdrawalEndsOn(farmId, pondId, species, harvestedAt);
        if (withdrawalEndsOn != null) {
            if (!request.isOverrideWithdrawal()) {
                throw new HarvestDuringWithdrawalException(species, withdrawalEndsOn);
            }
            String overrideReason = request.getOverrideReason() == null
                    ? null : request.getOverrideReason().trim();
            if (overrideReason == null || overrideReason.length() < 4
                    || overrideReason.length() > 500) {
                throw new BusinessException(
                        "overrideReason (4-500 characters) is required when bypassing a withdrawal period");
            }
        }

        long current = stock.getQuantity() == null ? 0L : stock.getQuantity();
        if (current < request.getQuantity()) {
            throw new InsufficientPondStockException(species, request.getQuantity(), current);
        }

        stock.setQuantity(current - request.getQuantity());
        stockRepository.save(stock);

        BigDecimal avgWeight = null;
        if (request.getTotalWeightKg() != null && request.getQuantity() > 0) {
            avgWeight = request.getTotalWeightKg().multiply(BigDecimal.valueOf(1000))
                    .divide(BigDecimal.valueOf(request.getQuantity()), 3, RoundingMode.HALF_UP);
        }

        Harvest record = Harvest.builder()
                .farmId(farmId).pondId(pondId).species(species)
                .quantity(request.getQuantity())
                .totalWeightKg(request.getTotalWeightKg())
                .harvestedAt(harvestedAt)
                .buyer(request.getBuyer()).notes(request.getNotes())
                .linkedIncomeId(request.getLinkedIncomeId())
                .overrideWithdrawal(request.isOverrideWithdrawal())
                .overrideReason(request.getOverrideReason())
                .avgWeightG(avgWeight).createdByUserId(userId).build();

        Harvest saved = harvestRepository.save(record);

        if (request.getSale() != null && request.getSale().isBook()) {
            HarvestRequest.HarvestSaleRequest sale = request.getSale();
            if (sale.getUnitPrice() == null) {
                throw new BusinessException("Sale requires unitPrice");
            }
            if (sale.getCurrency() == null) {
                throw new BusinessException("Sale requires currency");
            }
            if (request.getTotalWeightKg() == null) {
                throw new BusinessException("Sale requires totalWeightKg");
            }

            BigDecimal total = sale.getUnitPrice().multiply(request.getTotalWeightKg());
            saved.setCustomerName(sale.getCustomerName() != null
                    ? sale.getCustomerName() : request.getBuyer());
            saved.setUnitPrice(sale.getUnitPrice());
            saved.setSaleCurrency(sale.getCurrency());
            saved.setSaleTotal(total);
            saved.setAmountReceived(sale.getAmountReceived() != null
                    ? sale.getAmountReceived() : BigDecimal.ZERO);

            try {
                var cmd = new FinancePostingPort.IncomeCommand(
                        farmId, userId, pondId, "Fish sales",
                        saved.getAmountReceived(),
                        sale.getExpectedAmount() != null ? sale.getExpectedAmount() : total,
                        sale.getCurrency(),
                        "FISHERY_HARVEST",
                        saved.getId(),
                        saved.getCustomerName(),
                        sale.getUnitPrice(), "KG",
                        request.getTotalWeightKg(),
                        request.getHarvestedAt()
                );
                var result = financePostingPort.postIncome(cmd);
                saved.setIncomeBookingStatus(result.status().name());
                if (result.id() != null) {
                    saved.setLinkedIncomeId(result.id());
                }
            } catch (Exception e) {
                saved.setIncomeBookingStatus("UNBOOKED");
                saved.setIncomeBookingError(FisheryTextUtils.truncate(e.getMessage(), 255));
            }
            saved = harvestRepository.save(saved);
        }

        String movementReason = request.getBuyer() != null
                ? "Harvest to " + request.getBuyer() : "Harvest";
        if (request.isOverrideWithdrawal()) {
            movementReason += " (withdrawal override)";
        }

        stockLedger.record(pond, species, StockMovementType.HARVEST,
                -request.getQuantity(), null, request.getTotalWeightKg(),
                harvestedAt, movementReason, userId, saved.getId(), null);
        batchService.decrementFifo(farmId, pondId, species, request.getQuantity());

        return saved;
    }

    @Override
    @Transactional
    public Harvest addPayment(UUID pondId, UUID harvestId, HarvestPaymentRequest request,
                              UUID farmId, UUID userId) {
        PondLoader.loadActive(pondRepository, pondId, farmId);

        Harvest harvest = harvestRepository.findById(harvestId)
                .filter(h -> h.getFarmId().equals(farmId) && h.getPondId().equals(pondId))
                .orElseThrow(() -> new BusinessException(
                        "Harvest not found or does not belong to pond"));

        if (harvest.getVoidedAt() != null) {
            throw new BusinessException("Cannot add payment to a voided harvest");
        }

        HarvestPayment payment = HarvestPayment.builder()
                .farmId(farmId).harvestId(harvestId).amount(request.getAmount())
                .currency(harvest.getSaleCurrency() != null
                        ? harvest.getSaleCurrency() : Currency.XAF)
                .receivedOn(request.getReceivedOn()).notes(request.getNotes())
                .createdByUserId(userId).build();
        paymentRepository.save(payment);

        BigDecimal totalReceived = paymentRepository.sumAmountByHarvestId(harvestId);
        harvest.setAmountReceived(totalReceived != null
                ? totalReceived : BigDecimal.ZERO);
        harvestRepository.save(harvest);

        if (harvest.getLinkedIncomeId() != null) {
            financePostingPort.updateIncomePayment(farmId, "FISHERY_HARVEST",
                    harvestId, harvest.getAmountReceived());
        }
        return harvest;
    }

    @Override
    @Transactional
    public void voidHarvest(UUID pondId, UUID harvestId, HarvestVoidRequest request,
                            UUID farmId, UUID userId) {
        Pond pond = PondLoader.loadActive(pondRepository, pondId, farmId);

        Harvest harvest = harvestRepository.findById(harvestId)
                .filter(h -> h.getFarmId().equals(farmId) && h.getPondId().equals(pondId))
                .orElseThrow(() -> new BusinessException(
                        "Harvest not found or does not belong to pond"));

        if (harvest.getVoidedAt() != null) {
            throw new BusinessException("Harvest is already voided");
        }

        BigDecimal totalPayments = paymentRepository.sumAmountByHarvestId(harvestId);
        if (totalPayments != null && totalPayments.signum() > 0) {
            throw new BusinessException("Cannot void a harvest with recorded payments");
        }

        if (harvest.getLinkedIncomeId() != null) {
            financePostingPort.reverse(farmId, "FISHERY_HARVEST", harvestId);
        }

        PondStock stock = stockRepository
                .findByPondIdAndSpeciesForUpdate(harvest.getPondId(), harvest.getSpecies())
                .orElseGet(() -> PondStock.builder()
                        .pondId(harvest.getPondId()).species(harvest.getSpecies())
                        .quantity(0L).stockedAt(harvest.getHarvestedAt()).build());

        stock.setQuantity(stock.getQuantity() + harvest.getQuantity());
        stockRepository.save(stock);

        stockLedger.record(pond, harvest.getSpecies(), StockMovementType.VOID,
                harvest.getQuantity(), null, null, harvest.getHarvestedAt(),
                "Voided harvest: " + request.getReason(), userId, harvest.getId(), null);
        batchService.createBatch(farmId, harvest.getPondId(), harvest.getSpecies(),
                harvest.getQuantity(), harvest.getHarvestedAt());

        harvest.setVoidedAt(LocalDateTime.now());
        harvest.setVoidReason(request.getReason());
        harvest.setVoidedByUserId(userId);
        harvestRepository.save(harvest);
    }

    @Override
    @Transactional
    public void decrementForMortality(Pond pond, String species, long quantity,
                                      LocalDate occurredOn, String reason,
                                      UUID userId, UUID mortalityRecordId) {
        String normalized = SpeciesNormalizer.normalize(species);
        if (normalized == null) throw new BusinessException("Species is required");

        PondStock stock = stockRepository
                .findByPondIdAndSpeciesForUpdate(pond.getId(), normalized)
                .orElseThrow(() -> new BusinessException(
                        "No stock for species '" + normalized + "' in pond " + pond.getId()));

        LocalDate today = farmClock.today(pond.getFarmId());
        LocalDate eventDate = occurredOn != null ? occurredOn : today;
        StockValidator.validateNotFuture(eventDate, today, "Mortality date");
        StockValidator.validateEventDate(stock, eventDate, "Mortality date");

        long current = stock.getQuantity() == null ? 0L : stock.getQuantity();
        if (quantity <= 0L) throw new BusinessException("Mortality quantity must be greater than zero");
        if (current < quantity) {
            throw new InsufficientPondStockException(normalized, quantity, current);
        }

        stock.setQuantity(current - quantity);
        stockRepository.save(stock);
        stockLedger.record(pond, normalized, StockMovementType.MORTALITY,
                -quantity, null, null, eventDate, reason, userId, mortalityRecordId, null);
        batchService.decrementFifo(pond.getFarmId(), pond.getId(), normalized, quantity);
    }

    @Override
    @Transactional
    public void applyGrowthSampleIfNewer(Pond pond, String species,
                                         BigDecimal averageWeightG, LocalDate sampledAt) {
        String normalized = SpeciesNormalizer.normalize(species);
        if (normalized == null) return;

        LocalDate eventDate = sampledAt != null
                ? sampledAt : farmClock.today(pond.getFarmId());
        Optional<LocalDate> latest = growthSampleRepository
                .findLatestSampleDate(pond.getId(), normalized);
        if (latest.isPresent() && eventDate.isBefore(latest.get())) {
            log.debug("Skipping stock weight update for pond {} {} — back-dated sample {} < {}",
                    pond.getId(), normalized, eventDate, latest.get());
            return;
        }

        stockRepository.findByPondIdAndSpeciesForUpdate(pond.getId(), normalized)
                .ifPresent(s -> {
                    s.setAverageWeightG(averageWeightG);
                    s.setStage(stageResolver.resolve(averageWeightG));
                    stockRepository.save(s);
                });
    }

    @Override
    @Transactional
    public TransferResponse transfer(UUID fromPondId, TransferRequest request,
                                     UUID farmId, UUID userId) {
        if (fromPondId.equals(request.getToPondId())) {
            throw new BusinessException("Cannot transfer to the same pond");
        }
        String species = SpeciesNormalizer.normalize(request.getSpecies());
        if (species == null) throw new BusinessException("Species is required");
        if (request.getQuantity() == null || request.getQuantity() <= 0L) {
            throw new BusinessException("Quantity must be greater than zero");
        }

        Pond fromPond = PondLoader.loadActive(pondRepository, fromPondId, farmId);
        Pond toPond = PondLoader.loadActive(pondRepository, request.getToPondId(), farmId);

        Pond firstToLock = fromPondId.compareTo(request.getToPondId()) < 0 ? fromPond : toPond;
        Pond secondToLock = firstToLock == fromPond ? toPond : fromPond;
        pondRepository.findByIdAndFarmIdLiveForUpdate(firstToLock.getId(), farmId)
                .orElseThrow(() -> new PondNotFoundException("Pond not found"));
        pondRepository.findByIdAndFarmIdLiveForUpdate(secondToLock.getId(), farmId)
                .orElseThrow(() -> new PondNotFoundException("Pond not found"));

        PondStock fromStock = stockRepository
                .findByPondIdAndSpeciesForUpdate(fromPondId, species)
                .orElseThrow(() -> new BusinessException(
                        "No stock for species '" + species + "' in source pond " + fromPondId));

        LocalDate today = farmClock.today(farmId);
        LocalDate occurredOn = request.getOccurredOn() != null
                ? request.getOccurredOn() : today;
        StockValidator.validateNotFuture(occurredOn, today, "Transfer date");
        StockValidator.validateEventDate(fromStock, occurredOn, "Transfer date");

        long current = fromStock.getQuantity() == null ? 0L : fromStock.getQuantity();
        if (current < request.getQuantity()) {
            throw new InsufficientPondStockException(species, request.getQuantity(), current);
        }

        fromStock.setQuantity(current - request.getQuantity());
        PondStock savedFrom = stockRepository.save(fromStock);

        PondStock toStock = stockRepository
                .findByPondIdAndSpeciesForUpdate(request.getToPondId(), species)
                .orElseGet(() -> PondStock.builder()
                        .pondId(request.getToPondId()).species(species).quantity(0L)
                        .stockedAt(occurredOn).build());

        long destCurrent = toStock.getQuantity() == null ? 0L : toStock.getQuantity();
        BigDecimal incomingWeight = request.getAverageWeightG() != null
                ? request.getAverageWeightG() : fromStock.getAverageWeightG();
        long newDestQty = destCurrent + request.getQuantity();
        BigDecimal mergedDestAvg = StockCalculator.weightedAverage(
                toStock.getAverageWeightG(), destCurrent, incomingWeight, request.getQuantity());

        toStock.setQuantity(newDestQty);
        toStock.setAverageWeightG(mergedDestAvg);
        if (toStock.getStockedAt() == null) toStock.setStockedAt(occurredOn);
        PondStock savedTo = stockRepository.save(toStock);

        stockLedger.record(fromPond, species, StockMovementType.TRANSFER_OUT,
                -request.getQuantity(), request.getAverageWeightG(), null, occurredOn,
                request.getReason() != null ? request.getReason() : "Transfer out",
                userId, null, request.getToPondId());
        stockLedger.record(toPond, species, StockMovementType.TRANSFER_IN,
                request.getQuantity(), incomingWeight, null, occurredOn,
                request.getReason() != null ? request.getReason() : "Transfer in",
                userId, null, fromPondId);

        batchService.decrementFifo(farmId, fromPondId, species, request.getQuantity());
        batchService.createBatch(farmId, request.getToPondId(), species,
                request.getQuantity(), occurredOn);

        return TransferResponse.builder()
                .fromStock(pondMapper.toStockResponse(savedFrom))
                .toStock(pondMapper.toStockResponse(savedTo))
                .build();
    }

    @Override
    @Transactional
    public PondStock adjust(UUID pondId, AdjustStockRequest request, UUID farmId, UUID userId) {
        Pond pond = PondLoader.loadActive(pondRepository, pondId, farmId);
        String species = SpeciesNormalizer.normalize(request.getSpecies());
        if (species == null) throw new BusinessException("Species is required");
        if (request.getReason() == null || request.getReason().trim().length() < 4) {
            throw new BusinessException("Reason must be 4-500 characters");
        }
        if (request.getDeltaQuantity() == null && request.getNewQuantity() == null) {
            throw new BusinessException("Either deltaQuantity or newQuantity must be provided");
        }
        if (request.getDeltaQuantity() != null && request.getNewQuantity() != null) {
            throw new BusinessException("Provide only one of deltaQuantity or newQuantity");
        }

        PondStock stock = stockRepository.findByPondIdAndSpeciesForUpdate(pondId, species)
                .orElseThrow(() -> new BusinessException(
                        "No stock for species '" + species + "' in pond " + pondId));

        if (request.getExpectedVersion() != null
                && !request.getExpectedVersion().equals(stock.getVersion())) {
            throw new OptimisticLockException(request.getExpectedVersion(), stock.getVersion());
        }

        long current = stock.getQuantity() == null ? 0L : stock.getQuantity();
        long target;
        long delta;
        if (request.getDeltaQuantity() != null) {
            delta = request.getDeltaQuantity();
            target = current + delta;
        } else {
            target = request.getNewQuantity();
            delta = target - current;
        }
        if (target < 0) throw new BusinessException("Adjustment would make stock negative");
        if (delta == 0) throw new BusinessException("Adjustment would not change quantity");

        stock.setQuantity(target);
        PondStock saved = stockRepository.save(stock);
        stockLedger.record(pond, species, StockMovementType.ADJUSTMENT, delta,
                null, null, farmClock.today(farmId),
                request.getReason().trim(), userId, null, null);
        return saved;
    }

    @Override
    @Transactional
    public PondStock updateStockEntry(UUID pondId, UUID stockId, UpdateStockEntryRequest request,
                                      UUID farmId, UUID userId) {
        PondLoader.loadActive(pondRepository, pondId, farmId);
        PondStock stock = stockRepository.findById(stockId)
                .filter(s -> s.getPondId().equals(pondId))
                .orElseThrow(() -> new BusinessException("Stock row not found: " + stockId));

        if (request.getExpectedVersion() != null
                && !request.getExpectedVersion().equals(stock.getVersion())) {
            throw new OptimisticLockException(request.getExpectedVersion(), stock.getVersion());
        }
        if (request.getAverageWeightG() == null && request.getStage() == null) {
            throw new BusinessException("At least one of averageWeightG or stage is required");
        }

        if (request.getAverageWeightG() != null) {
            stock.setAverageWeightG(request.getAverageWeightG());
        }
        if (request.getStage() != null) {
            stock.setStage(request.getStage());
        }
        return stockRepository.save(stock);
    }

    @Override
    @Transactional
    public PondStock restoreForMortalityVoid(Pond pond, String species, long quantity,
                                             LocalDate occurredOn, String reason,
                                             UUID userId, UUID mortalityRecordId) {
        String normalized = SpeciesNormalizer.normalize(species);
        if (normalized == null) throw new BusinessException("Species is required");

        PondStock stock = stockRepository
                .findByPondIdAndSpeciesForUpdate(pond.getId(), normalized)
                .orElseGet(() -> PondStock.builder()
                        .pondId(pond.getId()).species(normalized).quantity(0L)
                        .stockedAt(occurredOn).build());

        stock.setQuantity((stock.getQuantity() == null ? 0L : stock.getQuantity()) + quantity);
        PondStock saved = stockRepository.save(stock);
        stockLedger.record(pond, normalized, StockMovementType.VOID,
                quantity, null, null, occurredOn, reason, userId, mortalityRecordId, null);
        batchService.createBatch(pond.getFarmId(), pond.getId(), normalized, quantity, occurredOn);
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<HarvestResponse> listHarvestsForPond(UUID farmId, UUID pondId, Pageable pageable) {
        PondLoader.load(pondRepository, pondId, farmId);
        Page<Harvest> page = harvestRepository.findByPondId(pondId, pageable);
        Map<UUID, String> names = personnelResolver.resolveNames(
                page.getContent().stream().map(Harvest::getCreatedByUserId)
                        .filter(Objects::nonNull).collect(Collectors.toSet()));
        return page.map(h -> fisheryOpsMapper.toResponse(h, names.get(h.getCreatedByUserId())));
    }

    @Override
    @Transactional(readOnly = true)
    public void exportHarvestsToCsv(UUID farmId, PrintWriter writer, LocalDate from, LocalDate to) {
        writer.println("ID,Date,Pond ID,Species,Quantity,Total Weight (kg),Buyer,Override Withdrawal,Created By");
        Page<Harvest> page = harvestRepository.findByFarmId(farmId, Pageable.unpaged());
        Map<UUID, String> names = personnelResolver.resolveNames(
                page.getContent().stream().map(Harvest::getCreatedByUserId)
                        .filter(Objects::nonNull).collect(Collectors.toSet()));
        for (Harvest h : page.getContent()) {
            if (from != null && h.getHarvestedAt().isBefore(from)) continue;
            if (to != null && h.getHarvestedAt().isAfter(to)) continue;
            String by = h.getCreatedByUserId() == null ? "N/A"
                    : names.getOrDefault(h.getCreatedByUserId(), "deleted-user");
            writer.printf("%s,%s,%s,%s,%s,%s,%s,%s,%s%n",
                    h.getId(), h.getHarvestedAt(), h.getPondId(),
                    FisheryCsvExporter.escape(h.getSpecies()), h.getQuantity(),
                    h.getTotalWeightKg() == null ? "" : h.getTotalWeightKg(),
                    FisheryCsvExporter.escape(h.getBuyer()), h.isOverrideWithdrawal(),
                    FisheryCsvExporter.escape(by));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PondFcrResponse getFcr(UUID farmId, UUID pondId, LocalDate from, LocalDate to) {
        PondLoader.loadActive(pondRepository, pondId, farmId);
        return fcrService.compute(pondId, farmId, from, to);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PondMovementResponse> getMovements(UUID farmId, UUID pondId, LocalDate from,
                                                   LocalDate to, StockMovementType type,
                                                   Pageable pageable) {
        PondLoader.loadActive(pondRepository, pondId, farmId);
        Page<PondStockMovement> page = movementRepository
                .findMovements(pondId, from, to, type, pageable);
        Map<UUID, String> names = personnelResolver.resolveNames(
                page.getContent().stream().map(PondStockMovement::getCreatedByUserId)
                        .filter(Objects::nonNull).collect(Collectors.toSet()));

        return page.map(m -> PondMovementResponse.builder()
                .id(m.getId()).pondId(m.getPondId()).species(m.getSpecies())
                .movementType(m.getMovementType()).quantityDelta(m.getQuantityDelta())
                .averageWeightG(m.getAverageWeightG()).totalWeightKg(m.getTotalWeightKg())
                .occurredOn(m.getOccurredOn()).relatedPondId(m.getRelatedPondId())
                .relatedRecordId(m.getRelatedRecordId()).reason(m.getReason())
                .recordedByName(m.getCreatedByUserId() == null ? "N/A"
                        : names.getOrDefault(m.getCreatedByUserId(), "deleted-user"))
                .build());
    }
}