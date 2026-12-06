package com.agriva.fishery.model.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class MortalityResponse {
    private UUID id;
    private UUID farmId;
    private UUID pondId;
    private String species;
    private Long quantity;
    private LocalDate recordedAt;
    private String suspectedCause;
    private UUID recordedByUserId;
    private String recordedByName;
    private LocalDateTime createdAt;
    private boolean voided;
    private String voidReason;
    private LocalDateTime voidedAt;
}