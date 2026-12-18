package com.agriva.payroll.mapper;

import com.agriva.payroll.model.dto.response.SalaryPaymentResponse;
import com.agriva.payroll.model.entity.SalaryPayment;
import com.agriva.shared.models.enums.Currency;
import com.agriva.shared.port.PersonnelLookupPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class SalaryMapper {

    private final PersonnelLookupPort personnelLookupPort;

    public SalaryPaymentResponse toResponse(SalaryPayment p) {
        String personnelName = p.getPersonnelId() == null ? null
                : personnelLookupPort.findByIdAndFarmId(p.getPersonnelId(), p.getFarmId())
                  .map(PersonnelLookupPort.PersonnelInfo::name)
                  .orElse("Unknown");

        Currency original = p.getCurrency() != null ? p.getCurrency() : Currency.XAF;

        return SalaryPaymentResponse.builder()
                .id(p.getId())
                .farmId(p.getFarmId())
                .personnelId(p.getPersonnelId())
                .personnelName(personnelName)
                .amount(p.getAmount())
                .currency(original)
                .paymentDate(p.getPaymentDate())
                .status(p.getStatus())
                .paymentReference(p.getPaymentReference())
                .expenseId(p.getExpenseId())
                .paidByUserId(p.getPaidByUserId())
                .createdAt(p.getCreatedAt())
                .conversionAvailable(false)
                .build();
    }
}