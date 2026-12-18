package com.agriva.finance.service;

import com.agriva.finance.model.dto.request.TransactionRequest;
import com.agriva.finance.model.dto.response.TransactionResponse;
import com.agriva.finance.model.dto.response.TransactionSummaryResponse;
import com.agriva.shared.models.enums.Currency;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.io.PrintWriter;
import java.util.Map;
import java.util.UUID;

public interface TransactionService {

    TransactionResponse create(TransactionRequest request, UUID farmId, UUID userId);

    Page<TransactionResponse> list(UUID farmId, Pageable pageable, Currency displayCurrency);

    TransactionResponse get(UUID id, UUID farmId, Currency displayCurrency);

    TransactionResponse update(UUID id, TransactionRequest request, UUID farmId, Currency displayCurrency);

    void delete(UUID id, UUID farmId);

    TransactionResponse post(UUID id, UUID farmId);

    TransactionResponse voidTransaction(UUID id, UUID farmId);

    TransactionSummaryResponse summary(UUID id, UUID farmId, Currency displayCurrency);

    int backfillFromIncome(UUID farmId, UUID userId);

    Map<String, Long> getStats(UUID farmId);

    void exportToCsv(UUID farmId, PrintWriter writer, Currency displayCurrency);

    default Page<TransactionResponse> list(UUID farmId, Pageable pageable) {
        return list(farmId, pageable, null);
    }

    default TransactionResponse get(UUID id, UUID farmId) {
        return get(id, farmId, null);
    }

    default TransactionResponse update(UUID id, TransactionRequest request, UUID farmId) {
        return update(id, request, farmId, null);
    }

    default TransactionSummaryResponse summary(UUID id, UUID farmId) {
        return summary(id, farmId, null);
    }

    default void exportToCsv(UUID farmId, PrintWriter writer) {
        exportToCsv(farmId, writer, null);
    }
}