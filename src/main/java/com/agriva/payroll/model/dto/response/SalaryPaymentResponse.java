package com.agriva.payroll.model.dto.response;

import com.agriva.payroll.model.enums.SalaryPaymentStatus;
import com.agriva.shared.models.enums.Currency;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SalaryPaymentResponse {

    private UUID id;
    private UUID farmId;
    private UUID personnelId;
    private String personnelName;
    private BigDecimal amount;
    private Currency currency;
    private BigDecimal convertedAmount;
    private Currency displayCurrency;
    private BigDecimal exchangeRate;
    private LocalDate exchangeRateDate;
    private boolean conversionAvailable;
    private LocalDate paymentDate;
    private SalaryPaymentStatus status;
    private String paymentReference;
    private UUID expenseId;
    private UUID paidByUserId;
    private LocalDateTime createdAt;
}