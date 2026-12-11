package com.agriva.farming.services;

import com.agriva.farming.model.dto.response.FarmDetailsResponse;
import com.agriva.farming.model.dto.response.FarmListResponse;

import java.util.Optional;
import java.util.UUID;

public interface FarmService {

    UUID createFarm(String name);

    void assignMaster(UUID farmId, UUID masterId);

    Optional<String> getFarmName(UUID farmId);

    FarmDetailsResponse getFarmDetails(UUID farmId);

    FarmListResponse getAllFarmDetails();

    void softDeleteFarm(UUID farmId);
}