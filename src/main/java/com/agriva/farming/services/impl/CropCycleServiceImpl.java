package com.agriva.farming.services.impl;

import com.agriva.farming.mapper.CropCycleMapper;
import com.agriva.farming.model.dto.requests.CropCycleRequest;
import com.agriva.farming.model.dto.response.CropCycleResponse;
import com.agriva.farming.model.entity.Crop;
import com.agriva.farming.model.entity.CropCycle;
import com.agriva.farming.model.entity.Field;
import com.agriva.farming.model.enums.CropCycleStatus;
import com.agriva.farming.repository.CropCycleRepository;
import com.agriva.farming.services.CropCycleService;
import com.agriva.farming.utils.CropCycleRules;
import com.agriva.farming.utils.CropCycleValidator;
import com.agriva.shared.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class CropCycleServiceImpl implements CropCycleService {

    private final CropCycleRepository cycleRepo;
    private final CropCycleValidator cycleValidator;
    private final CropCycleMapper mapper;

    @Override
    @Transactional(readOnly = true)
    public List<CropCycleResponse> getCycles(UUID farmId) {
        return cycleRepo.findByFarmIdLive(farmId).stream()
                .map(mapper::toResponse).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public CropCycleResponse getCycle(UUID id, UUID farmId) {
        return mapper.toResponse(cycleValidator.load(id, farmId));
    }

    @Override
    @Transactional
    public CropCycleResponse createCycle(CropCycleRequest req, UUID farmId) {
        cycleValidator.validateCreation(req);
        Field field = cycleValidator.loadField(req.getFieldId(), farmId);
        Crop crop = cycleValidator.loadCrop(req.getCropId(), farmId);

        LocalDate expectedHarvest = req.getExpectedHarvestDate() != null
                ? req.getExpectedHarvestDate()
                : CropCycleRules.expectedHarvestFor(crop, req.getPlantingDate());

        CropCycle cycle = CropCycle.builder()
                .farmId(farmId).field(field).crop(crop)
                .plantingDate(req.getPlantingDate())
                .expectedHarvestDate(expectedHarvest)
                .status(CropCycleRules.initialStatus())
                .notes(req.getNotes())
                .build();
        return mapper.toResponse(cycleRepo.save(cycle));
    }

    @Override
    @Transactional
    public CropCycleResponse updateCycleStatus(UUID id, String status, UUID farmId) {
        CropCycle cycle = cycleValidator.load(id, farmId);

        CropCycleStatus target;
        try {
            target = CropCycleStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BusinessException("Invalid cycle status: " + status);
        }

        cycleValidator.validateTransition(cycle.getStatus(), target);

        cycle.setStatus(target);
        if (target == CropCycleStatus.HARVESTED && cycle.getActualHarvestDate() == null) {
            cycle.setActualHarvestDate(LocalDate.now());
        }
        return mapper.toResponse(cycleRepo.save(cycle));
    }

    @Override
    @Transactional
    public void deleteCycle(UUID id, UUID farmId) {
        CropCycle cycle = cycleValidator.load(id, farmId);
        cycle.setDeletedAt(LocalDateTime.now());
        cycleRepo.save(cycle);
        log.info("Soft-deleted crop cycle {} from farm {}", id, farmId);
    }
}