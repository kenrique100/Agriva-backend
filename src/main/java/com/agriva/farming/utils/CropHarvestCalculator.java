package com.agriva.farming.utils;

import com.agriva.farming.model.dto.requests.HarvestRequest;
import com.agriva.farming.model.entity.CropCycle;
import com.agriva.farming.model.entity.Harvest;
import com.agriva.farming.model.enums.CropCycleStatus;
import com.agriva.farming.port.LinkedRecordLookupPort;
import com.agriva.farming.repository.HarvestRepository;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class CropHarvestCalculator {

    private final HarvestRepository harvestRepository;

    public Harvest load(UUID harvestId, UUID cycleId, UUID farmId) {
        Harvest h = harvestRepository.findById(harvestId)
                .orElseThrow(() -> new ResourceNotFoundException("Harvest not found"));
        if (!h.getFarmId().equals(farmId) || !h.getCropCycle().getId().equals(cycleId)) {
            throw new ResourceNotFoundException("Harvest not found for this cycle");
        }
        return h;
    }

    public void validateNewHarvest(CropCycle cycle, HarvestRequest req) {
        if (cycle.getStatus() == CropCycleStatus.HARVESTED) {
            throw new BusinessException(
                    "Cycle already harvested — reopen the cycle before logging another harvest");
        }
        if (req.getQuantity() == null || req.getQuantity().signum() <= 0) {
            throw new BusinessException("Harvest quantity must be positive");
        }
        if (harvestRepository.existsByCropCycleId(cycle.getId())) {
            throw new BusinessException(
                    "This cycle already has a harvest record. Update or delete it instead.");
        }
    }

    public void validateOwnership(UUID farmId, UUID linkedIncomeId, LinkedRecordLookupPort port) {
        if (linkedIncomeId != null && port != null
                && !port.incomeBelongsToFarm(farmId, linkedIncomeId)) {
            throw new BusinessException("Linked income does not belong to this farm");
        }
    }

    public void syncCycleAfterCreate(CropCycle cycle, HarvestRequest req) {
        cycle.setStatus(CropCycleStatus.HARVESTED);
        cycle.setActualHarvestDate(req.getHarvestDate());
    }

    public void syncCycleAfterUpdate(CropCycle cycle, Harvest updated) {
        if (cycle.getStatus() == CropCycleStatus.HARVESTED) {
            cycle.setActualHarvestDate(updated.getHarvestDate());
        }
    }

    public void syncCycleAfterDelete(CropCycle cycle, List<Harvest> remaining) {
        if (remaining.isEmpty() && cycle.getStatus() == CropCycleStatus.HARVESTED) {
            cycle.setStatus(CropCycleStatus.GROWING);
            cycle.setActualHarvestDate(null);
        }
    }
}