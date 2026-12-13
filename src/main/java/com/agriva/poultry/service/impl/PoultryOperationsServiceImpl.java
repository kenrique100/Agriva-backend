package com.agriva.poultry.service.impl;

import com.agriva.feeding.port.ConsumerType;
import com.agriva.feeding.port.FeedingHistoryPort;
import com.agriva.poultry.mapper.PoultryMapper;
import com.agriva.poultry.model.dto.request.EggRecordRequest;
import com.agriva.poultry.model.dto.request.MortalityRecordRequest;
import com.agriva.poultry.model.dto.request.WeightSampleRequest;
import com.agriva.poultry.model.dto.response.BatchFcrResponse;
import com.agriva.poultry.model.dto.response.EggRecordResponse;
import com.agriva.poultry.model.dto.response.MortalityRecordResponse;
import com.agriva.poultry.model.dto.response.WeightSampleResponse;
import com.agriva.poultry.model.entity.PoultryBatch;
import com.agriva.poultry.model.entity.PoultryEggRecord;
import com.agriva.poultry.model.entity.PoultryMortalityRecord;
import com.agriva.poultry.model.entity.PoultryPopulationMovement;
import com.agriva.poultry.model.entity.PoultryWeightSample;
import com.agriva.poultry.model.enums.PopulationMovementType;
import com.agriva.poultry.model.enums.PoultryBatchStatus;
import com.agriva.poultry.repository.PoultryBatchRepository;
import com.agriva.poultry.repository.PoultryEggRecordRepository;
import com.agriva.poultry.repository.PoultryMortalityRecordRepository;
import com.agriva.poultry.repository.PoultryPopulationMovementRepository;
import com.agriva.poultry.repository.PoultryWeightSampleRepository;
import com.agriva.poultry.service.PoultryOperationsService;
import com.agriva.poultry.util.PoultryCalculator;
import com.agriva.poultry.util.PoultryValidator;
import com.agriva.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PoultryOperationsServiceImpl implements PoultryOperationsService {

    private final PoultryBatchRepository batchRepo;
    private final PoultryMortalityRecordRepository mortalityRepo;
    private final PoultryWeightSampleRepository weightRepo;
    private final PoultryEggRecordRepository eggRepo;
    private final PoultryPopulationMovementRepository movementRepo;
    private final FeedingHistoryPort feedingHistoryPort;
    private final PoultryMapper mapper;

    @Override
    @Transactional
    public MortalityRecordResponse recordMortality(UUID batchId, MortalityRecordRequest request,
                                                   UUID farmId, UUID userId) {
        PoultryBatch batch = loadLocked(batchId, farmId);
        PoultryValidator.assertBatchActive(batch);
        PoultryValidator.assertPopulationAvailable(batch, request.getQuantity());

        batch.decreaseCount(request.getQuantity());
        batchRepo.save(batch);

        PoultryMortalityRecord saved = mortalityRepo.save(PoultryMortalityRecord.builder()
                .farmId(farmId)
                .batchId(batch.getId())
                .quantity(request.getQuantity())
                .recordedAt(request.getRecordedAt())
                .suspectedCause(request.getSuspectedCause())
                .recordedByUserId(userId)
                .build());

        movementRepo.save(PoultryPopulationMovement.builder()
                .farmId(farmId).houseId(batch.getHouseId()).batchId(batch.getId())
                .movementType(PopulationMovementType.MORTALITY)
                .quantityDelta(-request.getQuantity())
                .occurredOn(request.getRecordedAt())
                .reason(request.getSuspectedCause())
                .relatedRecordId(saved.getId())
                .createdByUserId(userId)
                .build());

        log.info("Poultry mortality {} — batch {} lost {} birds", saved.getId(),
                batch.getId(), request.getQuantity());
        return mapper.toMortalityResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MortalityRecordResponse> listMortality(UUID batchId, UUID farmId,
                                                       Pageable pageable) {
        batchRepo.findByIdAndFarmId(batchId, farmId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Poultry batch not found with ID: " + batchId));
        return mortalityRepo.findByBatchId(batchId, pageable).map(mapper::toMortalityResponse);
    }

    @Override
    @Transactional
    public WeightSampleResponse recordWeightSample(UUID batchId, WeightSampleRequest request,
                                                   UUID farmId, UUID userId) {
        PoultryBatch batch = loadLocked(batchId, farmId);
        PoultryValidator.assertBatchActive(batch);

        boolean isArrivalSample = batch.getArrivalDate() != null
                && batch.getArrivalDate().equals(request.getSampledAt());
        if (batch.getInitialAvgWeightG() == null && isArrivalSample) {
            batch.setInitialAvgWeightG(request.getAverageWeightG());
        }
        batch.setAverageWeightG(request.getAverageWeightG());
        batchRepo.save(batch);

        PoultryWeightSample saved = weightRepo.save(PoultryWeightSample.builder()
                .farmId(farmId)
                .batchId(batch.getId())
                .averageWeightG(request.getAverageWeightG())
                .sampleSize(request.getSampleSize())
                .sampledAt(request.getSampledAt())
                .recordedByUserId(userId)
                .build());

        log.info("Poultry weight sample {} — batch {} avg {}g (n={})",
                saved.getId(), batch.getId(), request.getAverageWeightG(),
                request.getSampleSize());
        return mapper.toWeightSampleResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<WeightSampleResponse> listWeightSamples(UUID batchId, UUID farmId,
                                                        Pageable pageable) {
        batchRepo.findByIdAndFarmId(batchId, farmId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Poultry batch not found with ID: " + batchId));
        return weightRepo.findByBatchId(batchId, pageable).map(mapper::toWeightSampleResponse);
    }

    @Override
    @Transactional
    public EggRecordResponse recordEggProduction(UUID batchId, EggRecordRequest request,
                                                 UUID farmId, UUID userId) {
        PoultryBatch batch = loadLocked(batchId, farmId);
        PoultryValidator.assertEggEligible(batch);
        PoultryValidator.assertEggCountsConsistent(request.getEggsCollected(),
                request.getBrokenEggs());

        PoultryEggRecord saved = eggRepo.save(PoultryEggRecord.builder()
                .farmId(farmId)
                .batchId(batch.getId())
                .eggsCollected(request.getEggsCollected())
                .brokenEggs(request.getBrokenEggs() == null ? 0 : request.getBrokenEggs())
                .recordedAt(request.getRecordedAt())
                .recordedByUserId(userId)
                .build());

        log.info("Poultry egg record {} — batch {} collected={} broken={}",
                saved.getId(), batch.getId(),
                request.getEggsCollected(), request.getBrokenEggs());
        return mapper.toEggRecordResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<EggRecordResponse> listEggRecords(UUID batchId, UUID farmId, Pageable pageable) {
        batchRepo.findByIdAndFarmId(batchId, farmId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Poultry batch not found with ID: " + batchId));
        return eggRepo.findByBatchId(batchId, pageable).map(mapper::toEggRecordResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public BatchFcrResponse computeFcr(UUID batchId, UUID farmId) {
        PoultryBatch batch = batchRepo.findByIdAndFarmId(batchId, farmId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Poultry batch not found with ID: " + batchId));

        LocalDate from = batch.getArrivalDate();
        LocalDate to = LocalDate.now();

        long activeBatches = batchRepo.findActiveByHouseId(batch.getHouseId()).size();

        BigDecimal feedConsumed = feedingHistoryPort.totalFeedConsumedKg(
                farmId, ConsumerType.POULTRY, batch.getHouseId(), from, to);

        BigDecimal initialBiomass = PoultryCalculator.biomassKg(
                batch.getInitialAvgWeightG(), batch.getInitialCount());
        BigDecimal currentBiomass = PoultryCalculator.biomassKg(
                batch.getAverageWeightG(), batch.getCurrentCount());

        BatchFcrResponse.BatchFcrResponseBuilder b = BatchFcrResponse.builder()
                .batchId(batch.getId())
                .houseId(batch.getHouseId())
                .from(from)
                .to(to)
                .feedConsumedKg(feedConsumed)
                .initialBiomassKg(initialBiomass)
                .currentBiomassKg(currentBiomass)
                .initialCount(batch.getInitialCount())
                .currentCount(batch.getCurrentCount())
                .initialAvgWeightG(batch.getInitialAvgWeightG())
                .currentAvgWeightG(batch.getAverageWeightG());

        if (batch.getStatus() != PoultryBatchStatus.ACTIVE) {
            return b.note("batch is not ACTIVE — FCR is only computed for live flocks").build();
        }
        if (activeBatches > 1) {
            return b.note("multiple active batches in house — FCR per batch is ambiguous until "
                    + "Feeding supplies batch-level consumption").build();
        }
        if (initialBiomass == null || currentBiomass == null) {
            return b.note("weight data missing — record an arrival weight (or provide "
                    + "initialAvgWeightG on creation) and at least one later sample").build();
        }

        BigDecimal weightGain = currentBiomass.subtract(initialBiomass);
        b.weightGainKg(weightGain);
        if (weightGain.signum() <= 0) {
            return b.note("weight gain is zero or negative — check your weight samples").build();
        }
        if (feedConsumed.signum() == 0) {
            return b.note("no feed has been delivered to the house since batch arrival").build();
        }

        BigDecimal fcr = PoultryCalculator.fcr(feedConsumed, weightGain);
        b.fcr(fcr);
        log.info("FCR computed for batch {} (house {}): feed={} kg, gain={} kg, FCR={}",
                batch.getId(), batch.getHouseId(), feedConsumed, weightGain, fcr);
        return b.build();
    }

    private PoultryBatch loadLocked(UUID batchId, UUID farmId) {
        return batchRepo.findByIdAndFarmIdForUpdate(batchId, farmId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Poultry batch not found with ID: " + batchId));
    }
}