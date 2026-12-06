package com.agriva.fishery.adapter;

import com.agriva.fishery.repository.FisheryBatchRepository;
import com.agriva.shared.port.FisheryBatchPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class FisheryBatchPortAdapter implements FisheryBatchPort {

    private final FisheryBatchRepository batchRepository;

    @Override
    public boolean exists(UUID farmId, UUID batchId) {
        if (farmId == null || batchId == null) return false;
        return batchRepository.findByIdAndFarmId(batchId, farmId).isPresent();
    }
}