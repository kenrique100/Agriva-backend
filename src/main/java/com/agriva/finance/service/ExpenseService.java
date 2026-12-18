package com.agriva.finance.service;

import com.agriva.finance.model.dto.request.ExpenseRequest;
import com.agriva.finance.model.dto.response.ExpenseResponse;
import com.agriva.finance.model.dto.response.ExpenseStagingResponse;
import com.agriva.finance.model.dto.response.ExpenseStatsResponse;
import com.agriva.finance.model.dto.response.ExpenseSubmissionAck;
import com.agriva.shared.models.dto.BatchStatusResponse;
import com.agriva.shared.models.dto.BatchUploadResponse;
import com.agriva.shared.models.dto.CursorPageResponse;
import com.agriva.shared.models.enums.Currency;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import java.io.PrintWriter;
import java.util.Map;
import java.util.UUID;

public interface ExpenseService {

    ExpenseSubmissionAck submitExpense(ExpenseRequest request, UUID farmId, UUID userId, String email);

    BatchUploadResponse bulkUpload(MultipartFile file, UUID farmId, UUID userId, String email);

    BatchStatusResponse bulkStatus(UUID batchId, UUID farmId);

    ExpenseResponse createDirect(ExpenseRequest request, UUID farmId, UUID userId);

    ExpenseResponse createLinked(ExpenseRequest request, UUID farmId, UUID userId);

    Page<ExpenseResponse> listExpenses(UUID farmId, Pageable pageable, Currency displayCurrency);

    Page<ExpenseResponse> listExpensesFiltered(UUID farmId, UUID pondId, String sourceType, Pageable pageable, Currency displayCurrency);

    ExpenseResponse getExpense(UUID id, UUID farmId, Currency displayCurrency);

    ExpenseResponse updateExpense(UUID id, ExpenseRequest request, UUID farmId, Currency displayCurrency);

    void deleteExpense(UUID id, UUID farmId);

    Page<ExpenseStagingResponse> listStaging(UUID farmId, String status, Pageable pageable);

    Map<String, Long> stagingStats(UUID farmId);

    CursorPageResponse<ExpenseResponse> listExpensesByCursorFiltered(UUID farmId, UUID pondId, String sourceType, String cursor, int size, Currency displayCurrency);

    ExpenseStatsResponse getStats(UUID farmId, Currency displayCurrency);

    void exportToCsv(UUID farmId, PrintWriter writer, Currency displayCurrency);

    default Page<ExpenseResponse> listExpenses(UUID farmId, Pageable pageable) {
        return listExpenses(farmId, pageable, null);
    }

    default Page<ExpenseResponse> listExpensesFiltered(UUID farmId, UUID pondId, String sourceType, Pageable pageable) {
        return listExpensesFiltered(farmId, pondId, sourceType, pageable, null);
    }

    default ExpenseResponse getExpense(UUID id, UUID farmId) {
        return getExpense(id, farmId, null);
    }

    default ExpenseResponse updateExpense(UUID id, ExpenseRequest request, UUID farmId) {
        return updateExpense(id, request, farmId, null);
    }

    default CursorPageResponse<ExpenseResponse> listExpensesByCursorFiltered(UUID farmId, UUID pondId, String sourceType, String cursor, int size) {
        return listExpensesByCursorFiltered(farmId, pondId, sourceType, cursor, size, null);
    }

    default ExpenseStatsResponse getStats(UUID farmId) {
        return getStats(farmId, null);
    }

    default void exportToCsv(UUID farmId, PrintWriter writer) {
        exportToCsv(farmId, writer, null);
    }
}