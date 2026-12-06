package com.agriva.fishery.service.impl;

import com.agriva.fishery.model.dto.response.FisheryBatchResponse;
import com.agriva.fishery.model.entity.FisheryBatch;
import com.agriva.fishery.repository.FisheryBatchRepository;
import com.agriva.fishery.repository.PondRepository;
import com.agriva.fishery.service.FisheryBatchService;
import com.agriva.fishery.util.SpeciesNormalizer;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.PondNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class FisheryBatchServiceImpl implements FisheryBatchService {

    private final FisheryBatchRepository batchRepository;
    private final PondRepository pondRepository;

    @Override
    @Transactional
    public void createBatch(UUID farmId, UUID pondId, String species,
                            long headCount, LocalDate startDate) {
        if (headCount <= 0L) {
            throw new BusinessException("headCount must be positive");
        }
        String normalized = SpeciesNormalizer.normalize(species);
        if (normalized == null) {
            throw new BusinessException("Species is required");
        }
        FisheryBatch batch = FisheryBatch.builder()
                .farmId(farmId)
                .pondId(pondId)
                .species(normalized)
                .initialHeadCount(headCount)
                .currentHeadCount(headCount)
                .startDate(startDate != null ? startDate : LocalDate.now())
                .status("ACTIVE")
                .build();
        batchRepository.save(batch);
        log.info("Created fishery batch for pond {} species '{}' headCount={} startDate={}",
                pondId, normalized, headCount, batch.getStartDate());
    }

    @Override
    @Transactional
    public void decrementFifo(UUID farmId, UUID pondId, String species, long quantity) {
        if (quantity <= 0L) return;

        String normalized = SpeciesNormalizer.normalize(species);
        if (normalized == null) return;

        List<FisheryBatch> activeBatches = batchRepository
                .findActiveForUpdateOrderedByStartDate(farmId, pondId, normalized);

        long remaining = quantity;
        for (FisheryBatch batch : activeBatches) {
            if (remaining <= 0L) break;
            long batchQty = batch.getCurrentHeadCount() == null ? 0L : batch.getCurrentHeadCount();
            long decrement = Math.min(batchQty, remaining);
            batch.setCurrentHeadCount(batchQty - decrement);
            if (batch.getCurrentHeadCount() == 0L) {
                batch.setStatus("CLOSED");
            }
            batchRepository.save(batch);
            remaining -= decrement;
        }

        if (remaining > 0L) {
            log.warn("Batch underflow for pond {} species '{}': {} fish could not be attributed "
                            + "to a batch (stock and batch totals have diverged). "
                            + "Consider a stock adjustment to reconcile.",
                    pondId, normalized, remaining);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Page<FisheryBatchResponse> listForPond(UUID farmId, UUID pondId, Pageable pageable) {
        pondRepository.findByIdAndFarmIdLive(pondId, farmId)
                .orElseThrow(() -> new PondNotFoundException("Pond not found with ID: " + pondId));
        return batchRepository.findByPondId(farmId, pondId, pageable).map(this::toResponse);
    }

    private FisheryBatchResponse toResponse(FisheryBatch b) {
        long initial = b.getInitialHeadCount() == null ? 0L : b.getInitialHeadCount();
        long current = b.getCurrentHeadCount() == null ? 0L : b.getCurrentHeadCount();
        BigDecimal survivalPct = initial > 0
                ? BigDecimal.valueOf(current)
                  .multiply(BigDecimal.valueOf(100))
                  .divide(BigDecimal.valueOf(initial), 2, RoundingMode.HALF_UP)
                : null;

        return FisheryBatchResponse.builder()
                .id(b.getId())
                .farmId(b.getFarmId())
                .pondId(b.getPondId())
                .species(b.getSpecies())
                .initialHeadCount(initial)
                .currentHeadCount(current)
                .startDate(b.getStartDate())
                .expectedHarvestDate(b.getExpectedHarvestDate())
                .status(b.getStatus())
                .createdAt(b.getCreatedAt())
                .headLoss(initial - current)
                .survivalPct(survivalPct)
                .build();
    }
}