package com.agriva.fishery.model.dto.response;

import com.agriva.fishery.model.enums.WaterSource;
import com.agriva.fishery.model.enums.WaterStatus;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Data
@Builder
public class WaterReadingResponse {
    private UUID id;
    private UUID pondId;
    private LocalDateTime measuredAt;
    private String session;
    private WaterSource source;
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
    private WaterStatus status;
    private Map<String, String> perParameterStatus;
    private String notes;
    private boolean voided;
    private LocalDateTime createdAt;
}