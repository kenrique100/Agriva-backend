package com.agriva.farming.services;

import com.agriva.farming.model.dto.requests.HarvestRequest;
import com.agriva.farming.model.dto.response.HarvestResponse;

import java.util.List;
import java.util.UUID;

public interface HarvestService {

    List<HarvestResponse> getHarvests(UUID cycleId, UUID farmId);

    HarvestResponse logHarvest(UUID cycleId, HarvestRequest req, UUID farmId);

    HarvestResponse updateHarvest(UUID cycleId, UUID harvestId, HarvestRequest req, UUID farmId);

    void deleteHarvest(UUID cycleId, UUID harvestId, UUID farmId);
}