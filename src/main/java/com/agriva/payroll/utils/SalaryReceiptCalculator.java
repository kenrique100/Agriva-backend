package com.agriva.payroll.utils;

import com.agriva.payroll.model.dto.response.SalaryReceiptLineItem;
import com.agriva.payroll.model.dto.response.SalaryReceiptResponse;
import com.agriva.task.model.entity.Task;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

@Component
public class SalaryReceiptCalculator {

    public SalaryReceiptResponse build(SalaryHelper.ReceiptData data) {
        Totals totals = computeTotals(data.tasks());
        List<SalaryReceiptLineItem> lines = buildLineItems(data.tasks());

        return SalaryReceiptResponse.builder()
                .receiptNumber("RCPT-" + data.payment().getPaymentReference())
                .issueDate(LocalDate.now())
                .farmName(data.farmName())
                .managerName(data.managerName())
                .personnelName(data.personnel().getName())
                .personnelNationalId(data.personnel().getNationalId())
                .department(data.personnel().getDepartment() != null
                        ? data.personnel().getDepartment().name() : null)
                .employmentDate(data.personnel().getDateOfEmployment())
                .amount(data.payment().getAmount())
                .currency(data.currency())
                .paymentDate(data.payment().getPaymentDate())
                .paymentReference(data.payment().getPaymentReference())
                .status(data.payment().getStatus().name())
                .tasks(lines)
                .totalExpectedHours(totals.expected())
                .totalActualHours(totals.actual())
                .overallProductivity(totals.rate())
                .workingDays(data.personnel().getWorkingDaysCount())
                .periodStartDate(data.periodStart())
                .periodEndDate(data.periodEnd())
                .build();
    }

    public Totals computeTotals(List<Task> tasks) {
        BigDecimal expected = tasks.stream()
                .map(t -> t.getExpectedHours() != null
                        ? BigDecimal.valueOf(t.getExpectedHours()) : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal actual = tasks.stream()
                .map(t -> t.getActualHours() != null
                        ? BigDecimal.valueOf(t.getActualHours()) : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal rate = expected.compareTo(BigDecimal.ZERO) > 0
                ? actual.divide(expected, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100))
                : BigDecimal.ZERO;
        return new Totals(expected, actual, rate);
    }

    public List<SalaryReceiptLineItem> buildLineItems(List<Task> tasks) {
        return tasks.stream().map(t -> {
            BigDecimal e = t.getExpectedHours() != null
                    ? BigDecimal.valueOf(t.getExpectedHours()) : BigDecimal.ZERO;
            BigDecimal a = t.getActualHours() != null
                    ? BigDecimal.valueOf(t.getActualHours()) : BigDecimal.ZERO;
            BigDecimal cr = e.compareTo(BigDecimal.ZERO) > 0
                    ? a.divide(e, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100))
                    : BigDecimal.ZERO;
            return SalaryReceiptLineItem.builder()
                    .title(t.getTitle())
                    .expectedHours(e)
                    .actualHours(a)
                    .completionRate(cr)
                    .status(t.getStatus().name())
                    .build();
        }).toList();
    }

    public record Totals(BigDecimal expected, BigDecimal actual, BigDecimal rate) {}
}