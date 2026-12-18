package com.agriva.payroll.service;

import com.agriva.payroll.model.dto.requests.SalaryPaymentRequest;
import com.agriva.payroll.model.dto.response.SalaryBulkUploadResponse;
import com.agriva.payroll.model.dto.response.SalaryPaymentResponse;
import com.agriva.payroll.model.dto.response.SalaryReceiptResponse;
import com.agriva.payroll.model.dto.response.StagedSalaryResponse;
import com.agriva.shared.models.enums.Currency;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;
import java.util.UUID;

public interface SalaryService {

    SalaryPaymentResponse create(SalaryPaymentRequest request, UUID farmId, UUID actorUserId,
                                 Currency displayCurrency);

    Page<SalaryPaymentResponse> list(UUID farmId, UUID personnelId, Pageable pageable,
                                     Currency displayCurrency);

    SalaryPaymentResponse get(UUID id, UUID farmId, Currency displayCurrency);

    void delete(UUID id, UUID farmId);

    SalaryReceiptResponse getReceipt(UUID id, UUID farmId, Currency displayCurrency);

    byte[] getReceiptPdf(UUID id, UUID farmId, Currency displayCurrency);

    SalaryBulkUploadResponse bulkUpload(MultipartFile file, UUID farmId, UUID userId, String email);

    Page<StagedSalaryResponse> listStaging(UUID farmId, String status, Pageable pageable);

    Map<String, Long> stagingStats(UUID farmId);
}