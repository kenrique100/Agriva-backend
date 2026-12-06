package com.agriva.fishery.service.impl;

import com.agriva.fishery.mapper.FisheryOpsMapper;
import com.agriva.fishery.mapper.PondMapper;
import com.agriva.fishery.model.dto.request.AdjustStockRequest;
import com.agriva.fishery.model.dto.request.HarvestRequest;
import com.agriva.fishery.model.dto.request.PondStockRequest;
import com.agriva.fishery.model.dto.request.TransferRequest;
import com.agriva.fishery.model.dto.request.UpdateStockEntryRequest;
import com.agriva.fishery.model.dto.response.HarvestResponse;
import com.agriva.fishery.model.dto.response.TransferResponse;
import com.agriva.fishery.model.entity.Harvest;
import com.agriva.fishery.model.entity.Pond;
import com.agriva.fishery.model.entity.PondStock;
import com.agriva.fishery.model.entity.PondStockMovement;
import com.agriva.fishery.model.enums.StockMovementType;
import com.agriva.fishery.repository.FisheryHarvestRepository;
import com.agriva.fishery.repository.GrowthSampleRepository;
import com.agriva.fishery.repository.PondRepository;
import com.agriva.fishery.repository.PondStockMovementRepository;
import com.agriva.fishery.repository.PondStockRepository;
import com.agriva.fishery.service.FisheryBatchService;
import com.agriva.fishery.service.PondStockService;
import com.agriva.fishery.service.StockUpsertResult;
import com.agriva.fishery.service.TreatmentService;
import com.agriva.fishery.util.FishStageResolver;
import com.agriva.fishery.util.SpeciesNormalizer;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.HarvestDuringWithdrawalException;
import com.agriva.shared.exception.InactivePondException;
import com.agriva.shared.exception.InsufficientPondStockException;
import com.agriva.shared.exception.OptimisticLockException;
import com.agriva.shared.exception.PondNotFoundException;
import com.agriva.shared.port.PersonnelLookupPort;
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
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PondStockServiceImpl implements PondStockService {

    private final PondRepository pondRepository;
    private final PondStockRepository stockRepository;
    private final PondStockMovementRepository movementRepository;
    private final GrowthSampleRepository growthSampleRepository;
    private final FisheryHarvestRepository harvestRepository;
    private final TreatmentService treatmentService;
    private final FisheryBatchService batchService;
    private final FishStageResolver stageResolver;
    private final PondMapper pondMapper;
    private final FisheryOpsMapper fisheryOpsMapper;
    private final PersonnelLookupPort personnelLookupPort;

    @Override
    @Transactional
    public StockUpsertResult addStock(UUID pondId, PondStockRequest request,
                                      UUID farmId, UUID userId) {
        Pond pond = loadActivePond(pondId, farmId);
        String normalizedSpecies = SpeciesNormalizer.normalize(request.getSpecies());
        if (normalizedSpecies == null) {
            throw new BusinessException("Species is required");
        }

        long incomingQty = request.getQuantity() == null ? 0L : request.getQuantity();
        if (incomingQty <= 0L) {
            throw new BusinessException("Quantity must be greater than zero");
        }
        LocalDate eventDate = request.getStockedAt() != null
                ? request.getStockedAt()
                : LocalDate.now();

        Optional<PondStock> existing =
                stockRepository.findByPondIdAndSpeciesForUpdate(pond.getId(), normalizedSpecies);

        if (existing.isPresent()) {
            PondStock stock = existing.get();
            long previousQty = stock.getQuantity() == null ? 0L : stock.getQuantity();
            long mergedQty = previousQty + incomingQty;

            BigDecimal mergedAvg = weightedAverage(
                    stock.getAverageWeightG(), previousQty,
                    request.getAverageWeightG(), incomingQty);

            stock.setQuantity(mergedQty);
            stock.setAverageWeightG(mergedAvg);
            if (request.getStage() != null) {
                stock.setStage(request.getStage());
            }
            if (request.getStockedAt() != null
                    && (stock.getStockedAt() == null
                    || request.getStockedAt().isBefore(stock.getStockedAt()))) {
                stock.setStockedAt(request.getStockedAt());
            }
            PondStock saved = stockRepository.save(stock);

            writeMovement(pond, saved.getSpecies(), StockMovementType.STOCKING,
                    incomingQty, request.getAverageWeightG(), null,
                    eventDate, "Restock", userId, null, null);

            batchService.createBatch(farmId, pondId, normalizedSpecies, incomingQty, eventDate);

            log.info("Merged stocking of {} {} into pond {} (was {}, now {})",
                    incomingQty, saved.getSpecies(), pondId, previousQty, mergedQty);
            return new StockUpsertResult(pondMapper.toStockResponse(saved), false);
        }

        PondStock fresh = PondStock.builder()
                .pondId(pond.getId())
                .species(normalizedSpecies)
                .quantity(incomingQty)
                .averageWeightG(request.getAverageWeightG())
                .stage(request.getStage())
                .stockedAt(eventDate)
                .build();
        PondStock saved = stockRepository.save(fresh);

        writeMovement(pond, saved.getSpecies(), StockMovementType.STOCKING,
                incomingQty, request.getAverageWeightG(), null,
                eventDate, "Initial stocking", userId, null, null);

        batchService.createBatch(farmId, pondId, normalizedSpecies, incomingQty, eventDate);

        log.info("Created stock row for {} {} in pond {} (qty={})",
                incomingQty, saved.getSpecies(), pondId, incomingQty);
        return new StockUpsertResult(pondMapper.toStockResponse(saved), true);
    }

    @Override
    @Transactional
    public PondStock decrementForMortality(Pond pond, String species, long quantity,
                                           LocalDate occurredOn, String reason,
                                           UUID userId, UUID mortalityRecordId) {
        String normalized = SpeciesNormalizer.normalize(species);
        if (normalized == null) {
            throw new BusinessException("Species is required");
        }

        PondStock stock = stockRepository
                .findByPondIdAndSpeciesForUpdate(pond.getId(), normalized)
                .orElseThrow(() -> new BusinessException(
                        "No stock for species '" + normalized + "' in pond " + pond.getId()));

        validateEventDate(stock, occurredOn, "Mortality date");

        long current = stock.getQuantity() == null ? 0L : stock.getQuantity();
        if (quantity <= 0L) {
            throw new BusinessException("Mortality quantity must be greater than zero");
        }
        if (current < quantity) {
            throw new InsufficientPondStockException(normalized, quantity, current);
        }

        stock.setQuantity(current - quantity);
        PondStock saved = stockRepository.save(stock);

        writeMovement(pond, saved.getSpecies(), StockMovementType.MORTALITY,
                -quantity, null, null, occurredOn, reason,
                userId, mortalityRecordId, null);

        batchService.decrementFifo(pond.getFarmId(), pond.getId(), normalized, quantity);

        return saved;
    }

    @Override
    @Transactional
    public void applyGrowthSampleIfNewer(Pond pond, String species,
                                         BigDecimal averageWeightG, LocalDate sampledAt) {
        String normalized = SpeciesNormalizer.normalize(species);
        if (normalized == null) return;

        Optional<LocalDate> latest =
                growthSampleRepository.findLatestSampleDate(pond.getId(), normalized);
        if (latest.isPresent() && sampledAt.isBefore(latest.get())) {
            log.debug("Skipping stock weight update for pond {} {} — back-dated sample {} < {}",
                    pond.getId(), normalized, sampledAt, latest.get());
            return;
        }

        stockRepository.findByPondIdAndSpeciesForUpdate(pond.getId(), normalized)
                .ifPresent(stock -> {
                    stock.setAverageWeightG(averageWeightG);
                    stock.setStage(stageResolver.resolve(averageWeightG));
                    stockRepository.save(stock);
                });
    }

    @Override
    @Transactional
    public Harvest harvest(UUID pondId, HarvestRequest request, UUID farmId, UUID userId) {
        Pond pond = loadActivePond(pondId, farmId);
        String species = SpeciesNormalizer.normalize(request.getSpecies());
        if (species == null) throw new BusinessException("Species is required");
        if (request.getQuantity() == null || request.getQuantity() <= 0L) {
            throw new BusinessException("Quantity must be greater than zero");
        }

        PondStock stock = stockRepository
                .findByPondIdAndSpeciesForUpdate(pondId, species)
                .orElseThrow(() -> new BusinessException(
                        "No stock for species '" + species + "' in pond " + pondId));

        validateEventDate(stock, request.getHarvestedAt(), "Harvest date");

        LocalDate withdrawalEndsOn = treatmentService.activeWithdrawalEndsOn(
                farmId, pondId, species, request.getHarvestedAt());
        if (withdrawalEndsOn != null) {
            if (!request.isOverrideWithdrawal()) {
                throw new HarvestDuringWithdrawalException(species, withdrawalEndsOn);
            }
            String overrideReason = request.getOverrideReason() == null
                    ? null : request.getOverrideReason().trim();
            if (overrideReason == null
                    || overrideReason.length() < 4
                    || overrideReason.length() > 500) {
                throw new BusinessException(
                        "overrideReason (4-500 characters) is required when bypassing a withdrawal period");
            }
            log.warn("Harvest of {} {} on pond {} OVERRIDES withdrawal ending {} (reason={}, user={})",
                    request.getQuantity(), species, pondId, withdrawalEndsOn, overrideReason, userId);
        }

        long current = stock.getQuantity() == null ? 0L : stock.getQuantity();
        if (current < request.getQuantity()) {
            throw new InsufficientPondStockException(species, request.getQuantity(), current);
        }

        stock.setQuantity(current - request.getQuantity());
        stockRepository.save(stock);

        Harvest record = harvestRepository.save(Harvest.builder()
                .farmId(farmId)
                .pondId(pondId)
                .species(species)
                .quantity(request.getQuantity())
                .totalWeightKg(request.getTotalWeightKg())
                .harvestedAt(request.getHarvestedAt())
                .buyer(request.getBuyer())
                .notes(request.getNotes())
                .linkedIncomeId(request.getLinkedIncomeId())
                .overrideWithdrawal(request.isOverrideWithdrawal())
                .overrideReason(request.getOverrideReason())
                .createdByUserId(userId)
                .build());

        String movementReason = request.getBuyer() != null
                ? "Harvest to " + request.getBuyer()
                : "Harvest";
        if (request.isOverrideWithdrawal()) {
            movementReason += " (withdrawal override)";
        }

        writeMovement(pond, species, StockMovementType.HARVEST,
                -request.getQuantity(), null, request.getTotalWeightKg(),
                request.getHarvestedAt(), movementReason, userId,
                record.getId(), null);

        batchService.decrementFifo(farmId, pondId, species, request.getQuantity());

        log.info("Harvest {} recorded for pond {} — {} {} ({} kg)",
                record.getId(), pondId, request.getQuantity(), species,
                request.getTotalWeightKg());
        return record;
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

        Pond fromPond = loadActivePond(fromPondId, farmId);
        Pond toPond   = loadActivePond(request.getToPondId(), farmId);

        Pond firstToLock  = fromPondId.compareTo(request.getToPondId()) < 0 ? fromPond : toPond;
        Pond secondToLock = firstToLock == fromPond ? toPond : fromPond;
        pondRepository.findByIdAndFarmIdLiveForUpdate(firstToLock.getId(), farmId)
                .orElseThrow(() -> new PondNotFoundException("Pond not found"));
        pondRepository.findByIdAndFarmIdLiveForUpdate(secondToLock.getId(), farmId)
                .orElseThrow(() -> new PondNotFoundException("Pond not found"));

        PondStock fromStock = stockRepository
                .findByPondIdAndSpeciesForUpdate(fromPondId, species)
                .orElseThrow(() -> new BusinessException(
                        "No stock for species '" + species + "' in source pond " + fromPondId));

        validateEventDate(fromStock, request.getOccurredOn(), "Transfer date");

        long current = fromStock.getQuantity() == null ? 0L : fromStock.getQuantity();
        if (current < request.getQuantity()) {
            throw new InsufficientPondStockException(species, request.getQuantity(), current);
        }

        fromStock.setQuantity(current - request.getQuantity());
        PondStock savedFrom = stockRepository.save(fromStock);

        PondStock toStock = stockRepository
                .findByPondIdAndSpeciesForUpdate(request.getToPondId(), species)
                .orElseGet(() -> PondStock.builder()
                        .pondId(request.getToPondId())
                        .species(species)
                        .quantity(0L)
                        .stockedAt(request.getOccurredOn())
                        .build());

        long destCurrent = toStock.getQuantity() == null ? 0L : toStock.getQuantity();
        BigDecimal incomingWeight = request.getAverageWeightG() != null
                ? request.getAverageWeightG()
                : fromStock.getAverageWeightG();
        long newDestQty = destCurrent + request.getQuantity();
        BigDecimal mergedDestAvg = weightedAverage(
                toStock.getAverageWeightG(), destCurrent,
                incomingWeight, request.getQuantity());

        toStock.setQuantity(newDestQty);
        toStock.setAverageWeightG(mergedDestAvg);
        if (toStock.getStockedAt() == null) {
            toStock.setStockedAt(request.getOccurredOn());
        }
        PondStock savedTo = stockRepository.save(toStock);

        writeMovement(fromPond, species, StockMovementType.TRANSFER_OUT,
                -request.getQuantity(), request.getAverageWeightG(), null,
                request.getOccurredOn(),
                request.getReason() != null ? request.getReason() : "Transfer out",
                userId, null, request.getToPondId());

        writeMovement(toPond, species, StockMovementType.TRANSFER_IN,
                request.getQuantity(), incomingWeight, null,
                request.getOccurredOn(),
                request.getReason() != null ? request.getReason() : "Transfer in",
                userId, null, fromPondId);

        batchService.decrementFifo(farmId, fromPondId, species, request.getQuantity());
        batchService.createBatch(farmId, request.getToPondId(), species,
                request.getQuantity(), request.getOccurredOn());

        log.info("Transfer of {} {} from pond {} to pond {} ({} -> {})",
                request.getQuantity(), species, fromPondId, request.getToPondId(),
                current, savedFrom.getQuantity());

        return TransferResponse.builder()
                .fromStock(pondMapper.toStockResponse(savedFrom))
                .toStock(pondMapper.toStockResponse(savedTo))
                .build();
    }

    @Override
    @Transactional
    public PondStock adjust(UUID pondId, AdjustStockRequest request, UUID farmId, UUID userId) {
        Pond pond = loadActivePond(pondId, farmId);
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

        PondStock stock = stockRepository
                .findByPondIdAndSpeciesForUpdate(pondId, species)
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

        writeMovement(pond, species, StockMovementType.ADJUSTMENT,
                delta, null, null, LocalDate.now(),
                request.getReason().trim(), userId, null, null);

        log.info("Adjusted pond {} {} from {} to {} (delta={}); cohorts untouched",
                pondId, species, current, target, delta);
        return saved;
    }

    @Override
    @Transactional
    public PondStock updateStockEntry(UUID pondId, UUID stockId,
                                      UpdateStockEntryRequest request,
                                      UUID farmId, UUID userId) {
        loadActivePond(pondId, farmId); // access + active check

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
                        .pondId(pond.getId())
                        .species(normalized)
                        .quantity(0L)
                        .stockedAt(occurredOn)
                        .build());

        stock.setQuantity((stock.getQuantity() == null ? 0L : stock.getQuantity()) + quantity);
        PondStock saved = stockRepository.save(stock);

        writeMovement(pond, normalized, StockMovementType.VOID,
                quantity, null, null, occurredOn, reason,
                userId, mortalityRecordId, null);

        batchService.createBatch(pond.getFarmId(), pond.getId(), normalized, quantity, occurredOn);

        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<HarvestResponse> listHarvestsForPond(UUID farmId, UUID pondId, Pageable pageable) {
        pondRepository.findByIdAndFarmIdLive(pondId, farmId)
                .orElseThrow(() -> new PondNotFoundException("Pond not found with ID: " + pondId));
        Page<Harvest> page = harvestRepository.findByPondId(pondId, pageable);
        Map<UUID, String> names = resolveNames(
                page.getContent().stream().map(Harvest::getCreatedByUserId)
                        .filter(Objects::nonNull).collect(Collectors.toSet()));
        return page.map(h -> fisheryOpsMapper.toResponse(h, names.get(h.getCreatedByUserId())));
    }

    @Override
    @Transactional(readOnly = true)
    public void exportHarvestsToCsv(UUID farmId, PrintWriter writer,
                                    LocalDate from, LocalDate to) {
        writer.println("ID,Date,Pond ID,Species,Quantity,Total Weight (kg),Buyer,Override Withdrawal,Created By");
        Page<Harvest> page = harvestRepository.findByFarmId(farmId, Pageable.unpaged());
        Map<UUID, String> names = resolveNames(
                page.getContent().stream().map(Harvest::getCreatedByUserId)
                        .filter(Objects::nonNull).collect(Collectors.toSet()));
        for (Harvest h : page.getContent()) {
            if (from != null && h.getHarvestedAt().isBefore(from)) continue;
            if (to != null && h.getHarvestedAt().isAfter(to)) continue;
            String by = h.getCreatedByUserId() == null
                    ? "N/A"
                    : names.getOrDefault(h.getCreatedByUserId(), "deleted-user");
            writer.printf("%s,%s,%s,%s,%s,%s,%s,%s,%s%n",
                    h.getId(),
                    h.getHarvestedAt(),
                    h.getPondId(),
                    escapeCsv(h.getSpecies()),
                    h.getQuantity(),
                    h.getTotalWeightKg() == null ? "" : h.getTotalWeightKg(),
                    escapeCsv(h.getBuyer()),
                    h.isOverrideWithdrawal(),
                    escapeCsv(by));
        }
    }

    private Pond loadActivePond(UUID id, UUID farmId) {
        Pond pond = pondRepository.findByIdAndFarmIdLive(id, farmId)
                .orElseThrow(() -> new PondNotFoundException("Pond not found with ID: " + id));
        if (!pond.isActive()) {
            throw new InactivePondException(pond.getName());
        }
        return pond;
    }

    private static void validateEventDate(PondStock stock, LocalDate eventDate, String label) {
        if (eventDate != null && stock.getStockedAt() != null
                && eventDate.isBefore(stock.getStockedAt())) {
            throw new BusinessException(String.format(
                    "%s %s cannot precede the stocking date %s for species '%s'",
                    label, eventDate, stock.getStockedAt(), stock.getSpecies()));
        }
    }

    private void writeMovement(Pond pond, String species, StockMovementType type,
                               long delta, BigDecimal avgWeightG, BigDecimal totalWeightKg,
                               LocalDate occurredOn, String reason, UUID userId,
                               UUID relatedRecordId, UUID relatedPondId) {
        movementRepository.save(PondStockMovement.builder()
                .farmId(pond.getFarmId())
                .pondId(pond.getId())
                .species(species)
                .movementType(type)
                .quantityDelta(delta)
                .averageWeightG(avgWeightG)
                .totalWeightKg(totalWeightKg)
                .occurredOn(occurredOn)
                .relatedPondId(relatedPondId)
                .relatedRecordId(relatedRecordId)
                .reason(reason)
                .createdByUserId(userId)
                .build());
    }

    private Map<UUID, String> resolveNames(Collection<UUID> userIds) {
        if (userIds == null || userIds.isEmpty()) return Map.of();
        Set<UUID> distinct = userIds.stream().filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<UUID, String> out = new HashMap<>();
        for (UUID uid : distinct) {
            personnelLookupPort.findByUserId(uid)
                    .ifPresent(p -> out.put(uid, p.name()));
        }
        return out;
    }

    private static String escapeCsv(String v) {
        if (v == null) return "";
        return v.contains(",") || v.contains("\"") || v.contains("\n")
                ? "\"" + v.replace("\"", "\"\"") + "\""
                : v;
    }

    private static BigDecimal weightedAverage(BigDecimal oldWeight, long oldQty,
                                              BigDecimal newWeight, long newQty) {
        if (newWeight == null && oldWeight == null) return null;
        if (newWeight == null) return oldWeight;
        if (oldWeight == null || oldQty == 0L) return newWeight;
        long total = oldQty + newQty;
        if (total <= 0L) return newWeight;
        return oldWeight.multiply(BigDecimal.valueOf(oldQty))
                .add(newWeight.multiply(BigDecimal.valueOf(newQty)))
                .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
    }
}