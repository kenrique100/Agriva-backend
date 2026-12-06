package com.agriva.fishery.model.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class FisheryReferenceResponse {

    private List<PondTypeInfoResponse> pondTypes;
    private List<String> species;
    private List<FishStageInfoResponse> stages;
    private List<String> dosageUnits;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class FishStageInfoResponse {
        private String code;
        private String displayName;
        private BigDecimal minWeightG;
        private BigDecimal maxWeightG;
    }
}