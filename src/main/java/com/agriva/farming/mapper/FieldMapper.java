package com.agriva.farming.mapper;

import com.agriva.farming.model.dto.response.FieldResponse;
import com.agriva.farming.model.entity.Field;
import org.springframework.stereotype.Component;

@Component
public class FieldMapper {

    public FieldResponse toResponse(Field f) {
        return new FieldResponse(f.getId(), f.getName(), f.getSizeHectares(), f.getSoilType());
    }
}