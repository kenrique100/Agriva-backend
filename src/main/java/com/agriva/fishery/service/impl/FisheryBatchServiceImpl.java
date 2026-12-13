package com.agriva.fishery.service.impl;

import com.agriva.fishery.mapper.FisheryBatchMapper;
import com.agriva.fishery.model.dto.response.FisheryBatchResponse;
import com.agriva.fishery.model.entity.FisheryBatch;
import com.agriva.fishery.repository.FisheryBatchRepository;
import com.agriva.fishery.repository.PondRepository;
import com.agriva.fishery.service.FisheryBatchService;
import com.agriva.fishery.util.PondLoader;
import com.agriva.fishery.util.SpeciesNormalizer;
import com.agriva.shared.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class FisheryBatchServiceImpl implements FisheryBatchService {

    private final FisheryBatchRepository batchRepository;
    private final PondRepository pondRepository;
    private final FisheryBatchMapper mapper;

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
                .farmId(farmId).pondId(pondId).species(normalized)
                .initialHeadCount(headCount).currentHeadCount(headCount)
                .startDate(startDate != null ? startDate : LocalDate.now())
                .status("ACTIVE").build();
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

        long available = activeBatches.stream()
                .mapToLong(b -> b.getCurrentHeadCount() == null ? 0L : b.getCurrentHeadCount())
                .sum();
        if (available < quantity) {
            throw new BusinessException(String.format(
                    "Batch underflow for pond %s species '%s': requested %d but only %d tracked in active batches. "
                            + "Reconcile batch totals or record a stock adjustment.",
                    pondId, normalized, quantity, available));
        }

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
    }

    @Override
    @Transactional(readOnly = true)
    public Page<FisheryBatchResponse> listForPond(UUID farmId, UUID pondId, Pageable pageable) {
        PondLoader.load(pondRepository, pondId, farmId);
        return batchRepository.findByPondId(farmId, pondId, pageable).map(mapper::toResponse);
    }
}