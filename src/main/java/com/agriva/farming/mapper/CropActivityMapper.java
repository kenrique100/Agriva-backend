package com.agriva.farming.mapper;

import com.agriva.farming.model.dto.response.CropActivityResponse;
import com.agriva.farming.model.entity.CropActivity;
import org.springframework.stereotype.Component;

@Component
public class CropActivityMapper {

    public CropActivityResponse toResponse(CropActivity ca) {
        return new CropActivityResponse(
                ca.getId(), ca.getCropCycle().getId(),
                ca.getActivityType().name(), ca.getActivityDate(), ca.getNotes(),
                ca.getLinkedExpenseId(), ca.getLinkedTaskId()
        );
    }
}