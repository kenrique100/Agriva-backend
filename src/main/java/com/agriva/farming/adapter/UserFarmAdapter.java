package com.agriva.farming.adapter;

import com.agriva.farming.model.dto.response.FarmDetailsResponse;
import com.agriva.farming.model.dto.response.FarmListResponse;
import com.agriva.farming.services.FarmService;
import com.agriva.identity.port.UserFarmPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class UserFarmAdapter implements UserFarmPort {

    private final FarmService farmService;

    @Override
    public UUID createFarmForMaster(String farmName) {
        return farmService.createFarm(farmName);
    }

    @Override
    public void assignMaster(UUID farmId, UUID masterId) {
        farmService.assignMaster(farmId, masterId);
    }

    @Override
    public Optional<String> getFarmName(UUID farmId) {
        return farmService.getFarmName(farmId);
    }

    @Override
    public FarmDetailsResponse getFarmDetails(UUID farmId) {
        return farmService.getFarmDetails(farmId);
    }

    @Override
    public FarmListResponse getAllFarmDetails() {
        return farmService.getAllFarmDetails();
    }

    @Override
    public void softDeleteFarm(UUID farmId) {
        farmService.softDeleteFarm(farmId);
    }
}