package com.agriva.farming.adapter;

import com.agriva.farming.repository.CropRepository;
import com.agriva.farming.repository.FieldRepository;
import com.agriva.farming.repository.StagedCropCycleRepository;
import com.agriva.identity.port.FarmDeletionPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class FarmingFarmDeletionAdapter implements FarmDeletionPort {

    private final StagedCropCycleRepository stagedRepo;
    private final FieldRepository fieldRepo;
    private final CropRepository cropRepo;

    @Override
    @Transactional
    public void deleteFarmData(UUID farmId) {
        stagedRepo.deleteByFarmId(farmId);
        fieldRepo.deleteByFarmId(farmId);
        cropRepo.deleteByFarmId(farmId);
        log.info("Farming cleanup complete for farm {}", farmId);
    }
}