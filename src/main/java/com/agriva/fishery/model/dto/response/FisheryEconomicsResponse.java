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
public class FisheryEconomicsResponse {

    private UUID pondId;
    private String pondName;
    private LocalDate from;
    private LocalDate to;
    private String currency;
    private String note;

    private Long harvestedCount;
    private BigDecimal harvestedKg;

    private BigDecimal incomeTotal;
    private long incomeRecords;

    private BigDecimal expenseTotal;
    private long expenseRecords;

    private BigDecimal feedKg;
    private BigDecimal feedCost;

    private BigDecimal totalCost;
    private BigDecimal profit;
    private BigDecimal costPerKgHarvested;
}