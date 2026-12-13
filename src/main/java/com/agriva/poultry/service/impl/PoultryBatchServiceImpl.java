package com.agriva.poultry.service.impl;

import com.agriva.poultry.mapper.PoultryMapper;
import com.agriva.poultry.model.dto.request.PoultryBatchRequest;
import com.agriva.poultry.model.dto.response.PoultryBatchResponse;
import com.agriva.poultry.model.entity.PoultryBatch;
import com.agriva.poultry.model.entity.PoultryHouse;
import com.agriva.poultry.model.entity.PoultryPopulationMovement;
import com.agriva.poultry.model.enums.PopulationMovementType;
import com.agriva.poultry.model.enums.PoultryBatchStatus;
import com.agriva.poultry.repository.PoultryBatchRepository;
import com.agriva.poultry.repository.PoultryHouseRepository;
import com.agriva.poultry.repository.PoultryPopulationMovementRepository;
import com.agriva.poultry.service.PoultryBatchService;
import com.agriva.poultry.util.PoultryBatchCodeGenerator;
import com.agriva.poultry.util.PoultryValidator;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PoultryBatchServiceImpl implements PoultryBatchService {

    private static final int MAX_CODE_ATTEMPTS = 3;

    private final PoultryBatchRepository batchRepository;
    private final PoultryHouseRepository houseRepository;
    private final PoultryPopulationMovementRepository movementRepository;
    private final PoultryMapper mapper;
    private final PoultryBatchCodeGenerator batchCodeGenerator;

    @Override
    @Transactional
    public PoultryBatchResponse createBatch(UUID houseId, PoultryBatchRequest req,
                                            UUID farmId, UUID userId) {
        PoultryValidator.assertCustomSpeciesNameForOther(req.getSpecies(),
                req.getCustomSpeciesName());

        PoultryHouse house = houseRepository.findByIdAndFarmIdLiveForUpdate(houseId, farmId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Poultry house not found with ID: " + houseId));

        long currentActive = batchRepository.sumPopulationByHouseAndStatus(
                houseId, PoultryBatchStatus.ACTIVE);
        PoultryValidator.assertHouseCapacity(house, req.getInitialCount(), currentActive);

        DataIntegrityViolationException last = null;
        for (int attempt = 1; attempt <= MAX_CODE_ATTEMPTS; attempt++) {
            String code = batchCodeGenerator.nextCode(farmId);
            try {
                PoultryBatch batch = PoultryBatch.builder()
                        .farmId(farmId)
                        .houseId(house.getId())
                        .species(req.getSpecies())
                        .customSpeciesName(req.getCustomSpeciesName())
                        .productionType(req.getProductionType())
                        .sex(req.getSex())
                        .growthStage(req.getGrowthStage())
                        .batchCode(code)
                        .initialCount(req.getInitialCount())
                        .currentCount(req.getInitialCount())
                        .arrivalDate(req.getArrivalDate())
                        .averageWeightG(req.getAverageWeightG())
                        .initialAvgWeightG(req.getAverageWeightG())
                        .status(PoultryBatchStatus.ACTIVE)
                        .build();
                PoultryBatch saved = batchRepository.saveAndFlush(batch);

                movementRepository.save(PoultryPopulationMovement.builder()
                        .farmId(farmId).houseId(house.getId()).batchId(saved.getId())
                        .movementType(PopulationMovementType.INITIAL_STOCKING)
                        .quantityDelta(req.getInitialCount())
                        .occurredOn(req.getArrivalDate())
                        .reason("Initial stocking")
                        .createdByUserId(userId)
                        .build());

                log.info("PoultryBatch {} created for farm {} (house={}, code={}, by={})",
                        saved.getId(), farmId, house.getId(), saved.getBatchCode(), userId);
                return mapper.toBatchResponse(saved, house.getName());
            } catch (DataIntegrityViolationException e) {
                last = e;
                log.warn("Batch code collision on attempt {}/{} (code={}): {}",
                        attempt, MAX_CODE_ATTEMPTS, code, e.getMessage());
            }
        }

        throw new BusinessException(
                "Could not allocate a unique batch code after " + MAX_CODE_ATTEMPTS
                        + " attempts"
                        + " — last error: " + last.getMessage());
    }

    @Override
    @Transactional(readOnly = true)
    public List<PoultryBatchResponse> listBatchesByHouse(UUID houseId, UUID farmId) {
        PoultryHouse house = houseRepository.findByIdAndFarmIdLive(houseId, farmId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Poultry house not found with ID: " + houseId));
        return batchRepository.findByHouseId(house.getId()).stream()
                .map(b -> mapper.toBatchResponse(b, house.getName()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PoultryBatchResponse> listBatchesByFarm(UUID farmId, Pageable pageable) {
        Page<PoultryBatch> page = batchRepository.findByFarmId(farmId, pageable);
        Map<UUID, String> houseNames = houseRepository
                .findByFarmIdLive(farmId, Pageable.unpaged())
                .getContent().stream()
                .collect(Collectors.toMap(PoultryHouse::getId, PoultryHouse::getName));
        return page.map(b -> mapper.toBatchResponse(b, houseNames.get(b.getHouseId())));
    }

    @Override
    @Transactional(readOnly = true)
    public PoultryBatchResponse getBatch(UUID id, UUID farmId) {
        PoultryBatch batch = batchRepository.findByIdAndFarmId(id, farmId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Poultry batch not found with ID: " + id));
        String houseName = houseRepository.findById(batch.getHouseId())
                .map(PoultryHouse::getName).orElse(null);
        return mapper.toBatchResponse(batch, houseName);
    }

    @Override
    @Transactional
    public PoultryBatchResponse updateStatus(UUID id, PoultryBatchStatus status, UUID farmId) {
        PoultryBatch batch = batchRepository.findByIdAndFarmIdForUpdate(id, farmId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Poultry batch not found with ID: " + id));

        PoultryBatchStatus previous = batch.getStatus();
        if (previous == status) {
            String houseName = houseRepository.findById(batch.getHouseId())
                    .map(PoultryHouse::getName).orElse(null);
            return mapper.toBatchResponse(batch, houseName);
        }

        if (status == PoultryBatchStatus.CULLED && previous == PoultryBatchStatus.ACTIVE) {
            long remaining = batch.getCurrentCount() == null ? 0L : batch.getCurrentCount();
            if (remaining > 0) {
                movementRepository.save(PoultryPopulationMovement.builder()
                        .farmId(farmId).houseId(batch.getHouseId()).batchId(batch.getId())
                        .movementType(PopulationMovementType.CULLED)
                        .quantityDelta(-remaining)
                        .occurredOn(java.time.LocalDate.now())
                        .reason("Batch culled")
                        .createdByUserId(null)
                        .build());
                batch.setCurrentCount(0L);
            }
        }

        batch.setStatus(status);
        PoultryBatch saved = batchRepository.save(batch);

        String houseName = houseRepository.findById(saved.getHouseId())
                .map(PoultryHouse::getName).orElse(null);
        log.info("Poultry batch {} status {} -> {} (farm={})", id, previous, status, farmId);
        return mapper.toBatchResponse(saved, houseName);
    }
}