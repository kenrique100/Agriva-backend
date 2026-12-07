package com.agriva.fishery.model.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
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

    private String view;
    private RevenueBlock revenue;
    private CostBlock costs;
    private ProductionBlock production;
    private MetricsBlock metrics;
    private boolean mixedCurrency;

    @Data @Builder
    public static class RevenueBlock {
        private BigDecimal sales;
        private BigDecimal received;
        private BigDecimal receivable;
        private BigDecimal harvestKg;
        private BigDecimal avgPricePerKg;
    }

    @Data @Builder
    public static class CostBlock {
        private BookedCosts booked;
        private AllocatedCosts allocated;
        private EstimatedCosts estimated;
        private UnbookedCosts unbooked;
    }

    @Data @Builder
    public static class BookedCosts {
        private Map<String, BigDecimal> byCategory;
        private BigDecimal total;
    }

    @Data @Builder
    public static class AllocatedCosts {
        private BigDecimal feed;
    }

    @Data @Builder
    public static class EstimatedCosts {
        private BigDecimal energy;
        private BigDecimal depreciation;
    }

    @Data @Builder
    public static class UnbookedCosts {
        private long count;
        private BigDecimal amount;
    }

    @Data @Builder
    public static class ProductionBlock {
        private BigDecimal harvestedKg;
        private BigDecimal harvestedCount;
        private BigDecimal fcr;
    }

    @Data @Builder
    public static class MetricsBlock {
        private BigDecimal grossMargin;
        private BigDecimal grossMarginPct;
        private BigDecimal costPerKgProduced;
        private BigDecimal breakEvenPricePerKg;
    }
}