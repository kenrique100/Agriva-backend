package com.agriva.farming.services.impl;

import com.agriva.farming.mapper.CropActivityMapper;
import com.agriva.farming.model.dto.requests.CropActivityRequest;
import com.agriva.farming.model.dto.response.CropActivityResponse;
import com.agriva.farming.model.entity.CropActivity;
import com.agriva.farming.model.entity.CropCycle;
import com.agriva.farming.port.LinkedRecordLookupPort;
import com.agriva.farming.repository.CropActivityRepository;
import com.agriva.farming.services.CropActivityService;
import com.agriva.farming.utils.CropCycleValidator;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CropActivityServiceImpl implements CropActivityService {

    private final CropActivityRepository activityRepo;
    private final CropCycleValidator cycleValidator;
    private final LinkedRecordLookupPort linkedRecordPort;
    private final CropActivityMapper mapper;

    @Override
    @Transactional(readOnly = true)
    public List<CropActivityResponse> getActivities(UUID cycleId, UUID farmId) {
        cycleValidator.load(cycleId, farmId);
        return activityRepo.findByCropCycleIdOrderByActivityDateDesc(cycleId).stream()
                .map(mapper::toResponse).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public CropActivityResponse logActivity(UUID cycleId, CropActivityRequest req,
                                            UUID farmId, UUID userId) {
        CropCycle cycle = cycleValidator.load(cycleId, farmId);
        validateLinks(req, farmId);
        CropActivity activity = CropActivity.builder()
                .farmId(farmId).cropCycle(cycle).loggedByUserId(userId)
                .activityType(req.getActivityType()).activityDate(req.getActivityDate())
                .notes(req.getNotes()).linkedExpenseId(req.getLinkedExpenseId())
                .linkedTaskId(req.getLinkedTaskId())
                .build();
        return mapper.toResponse(activityRepo.save(activity));
    }

    @Override
    @Transactional
    public CropActivityResponse updateActivity(UUID cycleId, UUID activityId,
                                               CropActivityRequest req, UUID farmId) {
        cycleValidator.load(cycleId, farmId);
        CropActivity activity = activityRepo.findByIdAndCycleIdAndFarmId(activityId, cycleId, farmId)
                .orElseThrow(() -> new ResourceNotFoundException("Activity not found for this cycle"));
        validateLinks(req, farmId);
        activity.setActivityType(req.getActivityType());
        activity.setActivityDate(req.getActivityDate());
        activity.setNotes(req.getNotes());
        activity.setLinkedExpenseId(req.getLinkedExpenseId());
        activity.setLinkedTaskId(req.getLinkedTaskId());
        return mapper.toResponse(activityRepo.save(activity));
    }

    @Override
    @Transactional
    public void deleteActivity(UUID cycleId, UUID activityId, UUID farmId) {
        cycleValidator.load(cycleId, farmId);
        CropActivity activity = activityRepo.findByIdAndCycleIdAndFarmId(activityId, cycleId, farmId)
                .orElseThrow(() -> new ResourceNotFoundException("Activity not found for this cycle"));
        activityRepo.delete(activity);
    }

    private void validateLinks(CropActivityRequest req, UUID farmId) {
        if (req.getLinkedExpenseId() != null
                && !linkedRecordPort.expenseBelongsToFarm(farmId, req.getLinkedExpenseId())) {
            throw new BusinessException("Linked expense does not belong to this farm");
        }
        if (req.getLinkedTaskId() != null
                && !linkedRecordPort.taskBelongsToFarm(farmId, req.getLinkedTaskId())) {
            throw new BusinessException("Linked task does not belong to this farm");
        }
    }
}