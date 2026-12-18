package com.agriva.finance.service;

import com.agriva.finance.model.dto.request.InvestmentRequest;
import com.agriva.finance.model.dto.response.InvestmentResponse;
import com.agriva.shared.models.enums.Currency;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface InvestmentService {

    InvestmentResponse createInvestment(InvestmentRequest request, UUID farmId, UUID userId);

    Page<InvestmentResponse> listInvestments(UUID farmId, Pageable pageable, Currency displayCurrency);

    InvestmentResponse getInvestment(UUID id, UUID farmId, Currency displayCurrency);

    InvestmentResponse getActive(UUID farmId, Currency displayCurrency);

    InvestmentResponse updateInvestment(UUID id, InvestmentRequest request, UUID farmId, Currency displayCurrency);

    void deleteInvestment(UUID id, UUID farmId);

    InvestmentResponse activate(UUID id, UUID farmId);

    InvestmentResponse deactivate(UUID id, UUID farmId);

    default Page<InvestmentResponse> listInvestments(UUID farmId, Pageable pageable) {
        return listInvestments(farmId, pageable, null);
    }

    default InvestmentResponse getInvestment(UUID id, UUID farmId) {
        return getInvestment(id, farmId, null);
    }

    default InvestmentResponse getActive(UUID farmId) {
        return getActive(farmId, null);
    }

    default InvestmentResponse updateInvestment(UUID id, InvestmentRequest request, UUID farmId) {
        return updateInvestment(id, request, farmId, null);
    }
}