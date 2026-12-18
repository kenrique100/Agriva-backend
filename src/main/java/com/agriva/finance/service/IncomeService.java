package com.agriva.finance.service;

import com.agriva.finance.model.dto.request.IncomeRequest;
import com.agriva.finance.model.dto.response.IncomeResponse;
import com.agriva.finance.model.dto.response.IncomeStagingResponse;
import com.agriva.finance.model.dto.response.IncomeStatsResponse;
import com.agriva.finance.model.dto.response.IncomeSubmissionAck;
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

public interface IncomeService {

    IncomeSubmissionAck submitIncome(IncomeRequest request, UUID farmId, UUID userId, String email);

    IncomeResponse createDirect(IncomeRequest request, UUID farmId, UUID userId);

    IncomeResponse createLinked(IncomeRequest request, UUID farmId, UUID userId);

    BatchUploadResponse bulkUpload(MultipartFile file, UUID farmId, UUID userId, String email);

    BatchStatusResponse bulkStatus(UUID batchId, UUID farmId);

    Page<IncomeResponse> listIncomeFiltered(UUID farmId, UUID pondId, String sourceType, Pageable pageable, Currency displayCurrency);

    IncomeResponse getIncome(UUID id, UUID farmId, Currency displayCurrency);

    IncomeResponse updateIncome(UUID id, IncomeRequest request, UUID farmId, Currency displayCurrency);

    void deleteIncome(UUID id, UUID farmId);

    Page<IncomeStagingResponse> listStaging(UUID farmId, String status, Pageable pageable);

    Map<String, Long> stagingStats(UUID farmId);

    IncomeStatsResponse getStats(UUID farmId, Currency displayCurrency);

    CursorPageResponse<IncomeResponse> listIncomeByCursorFiltered(UUID farmId, UUID pondId, String sourceType, String cursor, int size, Currency displayCurrency);

    void exportToCsv(UUID farmId, PrintWriter writer, Currency displayCurrency);

    default Page<IncomeResponse> listIncomeFiltered(UUID farmId, UUID pondId, String sourceType, Pageable pageable) {
        return listIncomeFiltered(farmId, pondId, sourceType, pageable, null);
    }

    default IncomeResponse getIncome(UUID id, UUID farmId) {
        return getIncome(id, farmId, null);
    }

    default IncomeResponse updateIncome(UUID id, IncomeRequest request, UUID farmId) {
        return updateIncome(id, request, farmId, null);
    }

    default IncomeStatsResponse getStats(UUID farmId) {
        return getStats(farmId, null);
    }

    default CursorPageResponse<IncomeResponse> listIncomeByCursorFiltered(UUID farmId, UUID pondId, String sourceType, String cursor, int size) {
        return listIncomeByCursorFiltered(farmId, pondId, sourceType, cursor, size, null);
    }

    default void exportToCsv(UUID farmId, PrintWriter writer) {
        exportToCsv(farmId, writer, null);
    }
}