package com.agriva.farming.services;

import com.agriva.farming.model.dto.requests.CropActivityRequest;
import com.agriva.farming.model.dto.response.CropActivityResponse;

import java.util.List;
import java.util.UUID;

public interface CropActivityService {

    List<CropActivityResponse> getActivities(UUID cycleId, UUID farmId);

    CropActivityResponse logActivity(UUID cycleId, CropActivityRequest req, UUID farmId, UUID userId);

    CropActivityResponse updateActivity(UUID cycleId, UUID activityId, CropActivityRequest req, UUID farmId);

    void deleteActivity(UUID cycleId, UUID activityId, UUID farmId);
}