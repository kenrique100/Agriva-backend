package com.agriva.fishery.model.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PondFcrResponse {

    private UUID pondId;
    private LocalDate from;
    private LocalDate to;
    private BigDecimal feedConsumedKg;
    private BigDecimal biomassStartKg;
    private BigDecimal biomassEndKg;
    private BigDecimal harvestedKg;
    private BigDecimal weightGainKg;
    private BigDecimal fcr;
    private String note;
}