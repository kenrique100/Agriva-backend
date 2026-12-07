package com.agriva.fishery.model.dto.request;

import com.agriva.fishery.model.enums.WaterSource;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class WaterReadingRequest {
    @NotNull
    private LocalDateTime measuredAt;
    private String session = "MORNING";
    private WaterSource source = WaterSource.MANUAL;
    private BigDecimal temperatureC;
    private BigDecimal dissolvedOxygenMgL;
    private BigDecimal ph;
    private BigDecimal ammoniaMgL;
    private BigDecimal nitriteMgL;
    private BigDecimal nitrateMgL;
    private BigDecimal alkalinityMgL;
    private BigDecimal hardnessMgL;
    private BigDecimal salinityPpt;
    private BigDecimal turbidityNtu;
    private String notes;
}