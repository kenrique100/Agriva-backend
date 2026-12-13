package com.agriva.farming.mapper;

import com.agriva.farming.model.dto.response.HarvestResponse;
import com.agriva.farming.model.entity.Harvest;
import org.springframework.stereotype.Component;

@Component
public class HarvestMapper {

    public HarvestResponse toResponse(Harvest h) {
        return new HarvestResponse(
                h.getId(), h.getCropCycle().getId(), h.getHarvestDate(),
                h.getQuantity(), h.getUnit(), h.getQualityGrade(), h.getLinkedIncomeId()
        );
    }
}