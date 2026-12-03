package com.agriva.fishery.model.dto.response;

import com.agriva.fishery.model.enums.PondType;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PondTypeInfoResponse {

    private String code;
    private String displayName;
    private String growthManagement;
    private String investmentBand;
    private String managementComplexity;
    private String description;

    public static PondTypeInfoResponse from(PondType type) {
        if (type == null) return null;
        return PondTypeInfoResponse.builder()
                .code(type.name())
                .displayName(type.getDisplayName())
                .growthManagement(type.getGrowthManagement().getDisplayName())
                .investmentBand(type.getInvestmentBand().getDisplayName())
                .managementComplexity(type.getManagementComplexity().getDisplayName())
                .description(type.getDescription())
                .build();
    }
}