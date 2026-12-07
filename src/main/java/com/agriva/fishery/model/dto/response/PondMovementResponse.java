package com.agriva.fishery.model.dto.response;

import com.agriva.fishery.model.enums.StockMovementType;
import lombok.Builder;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Data
@Builder
public class PondMovementResponse {
    private UUID id;
    private UUID pondId;
    private String species;
    private StockMovementType movementType;
    private Long quantityDelta;
    private BigDecimal averageWeightG;
    private BigDecimal totalWeightKg;
    private LocalDate occurredOn;
    private UUID relatedPondId;
    private UUID relatedRecordId;
    private String reason;
    private String recordedByName;
}