package com.agriva.farming.services.impl;

import com.agriva.farming.mapper.HarvestMapper;
import com.agriva.farming.model.dto.requests.HarvestRequest;
import com.agriva.farming.model.dto.response.HarvestResponse;
import com.agriva.farming.model.entity.CropCycle;
import com.agriva.farming.model.entity.Harvest;
import com.agriva.farming.port.LinkedRecordLookupPort;
import com.agriva.farming.repository.CropCycleRepository;
import com.agriva.farming.repository.HarvestRepository;
import com.agriva.farming.services.HarvestService;
import com.agriva.farming.utils.CropCycleValidator;
import com.agriva.farming.utils.CropHarvestCalculator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class HarvestServiceImpl implements HarvestService {

    private final HarvestRepository harvestRepo;
    private final CropCycleRepository cycleRepo;
    private final CropCycleValidator cycleValidator;
    private final CropHarvestCalculator harvestCalculator;
    private final LinkedRecordLookupPort linkedRecordPort;
    private final HarvestMapper mapper;

    @Override
    @Transactional(readOnly = true)
    public List<HarvestResponse> getHarvests(UUID cycleId, UUID farmId) {
        cycleValidator.load(cycleId, farmId);
        return harvestRepo.findByCropCycleId(cycleId).stream()
                .map(mapper::toResponse).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public HarvestResponse logHarvest(UUID cycleId, HarvestRequest req, UUID farmId) {
        CropCycle cycle = cycleValidator.load(cycleId, farmId);
        harvestCalculator.validateNewHarvest(cycle, req);
        harvestCalculator.validateOwnership(farmId, req.getLinkedIncomeId(), linkedRecordPort);

        Harvest harvest = Harvest.builder()
                .farmId(farmId).cropCycle(cycle)
                .harvestDate(req.getHarvestDate()).quantity(req.getQuantity())
                .unit(req.getUnit()).qualityGrade(req.getQualityGrade())
                .linkedIncomeId(req.getLinkedIncomeId())
                .build();

        harvestCalculator.syncCycleAfterCreate(cycle, req);
        cycleRepo.save(cycle);
        return mapper.toResponse(harvestRepo.save(harvest));
    }

    @Override
    @Transactional
    public HarvestResponse updateHarvest(UUID cycleId, UUID harvestId,
                                         HarvestRequest req, UUID farmId) {
        CropCycle cycle = cycleValidator.load(cycleId, farmId);
        Harvest harvest = harvestCalculator.load(harvestId, cycleId, farmId);
        harvestCalculator.validateOwnership(farmId, req.getLinkedIncomeId(), linkedRecordPort);

        harvest.setHarvestDate(req.getHarvestDate());
        harvest.setQuantity(req.getQuantity());
        harvest.setUnit(req.getUnit());
        harvest.setQualityGrade(req.getQualityGrade());
        harvest.setLinkedIncomeId(req.getLinkedIncomeId());

        Harvest saved = harvestRepo.save(harvest);
        harvestCalculator.syncCycleAfterUpdate(cycle, saved);
        cycleRepo.save(cycle);
        return mapper.toResponse(saved);
    }

    @Override
    @Transactional
    public void deleteHarvest(UUID cycleId, UUID harvestId, UUID farmId) {
        CropCycle cycle = cycleValidator.load(cycleId, farmId);
        Harvest harvest = harvestCalculator.load(harvestId, cycleId, farmId);
        harvestRepo.delete(harvest);

        List<Harvest> remaining = harvestRepo.findByCropCycleId(cycleId);
        harvestCalculator.syncCycleAfterDelete(cycle, remaining);
        cycleRepo.save(cycle);
    }
}