package com.agriva.payroll.service.impl;

import com.agriva.finance.model.dto.response.ExpenseResponse;
import com.agriva.finance.service.ExpenseService;
import com.agriva.payroll.kafka.producer.SalaryProducer;
import com.agriva.payroll.mapper.SalaryMapper;
import com.agriva.payroll.model.dto.requests.SalaryPaymentRequest;
import com.agriva.payroll.model.dto.requests.SalarySubmissionEvent;
import com.agriva.payroll.model.dto.response.*;
import com.agriva.payroll.model.entity.SalaryPayment;
import com.agriva.payroll.model.entity.StagedSalary;
import com.agriva.payroll.model.enums.SalaryPaymentStatus;
import com.agriva.payroll.model.enums.StagedSalaryStatus;
import com.agriva.payroll.repository.SalaryPaymentRepository;
import com.agriva.payroll.repository.StagedSalaryRepository;
import com.agriva.payroll.service.PdfReceiptService;
import com.agriva.payroll.service.SalaryService;
import com.agriva.payroll.utils.SalaryExcelParser;
import com.agriva.payroll.utils.SalaryHelper;
import com.agriva.payroll.utils.SalaryReceiptCalculator;
import com.agriva.payroll.utils.SalaryReferenceGenerator;
import com.agriva.payroll.utils.SalaryValidator;
import com.agriva.personnel.models.entity.Personnel;
import com.agriva.shared.currency.CurrencyConversionResult;
import com.agriva.shared.currency.CurrencyConversionService;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.models.enums.Currency;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class SalaryServiceImpl implements SalaryService {

    private final SalaryPaymentRepository salaryRepository;
    private final StagedSalaryRepository stagedRepo;
    private final ExpenseService expenseService;
    private final SalaryValidator validator;
    private final SalaryMapper mapper;
    private final PdfReceiptService pdfReceiptService;
    private final SalaryProducer salaryProducer;
    private final SalaryExcelParser excelParser;
    private final ObjectMapper objectMapper;
    private final SalaryHelper helper;
    private final SalaryReferenceGenerator referenceGenerator;
    private final SalaryReceiptCalculator receiptCalculator;
    private final CurrencyConversionService conversionService;

    @Override
    @Transactional
    public SalaryPaymentResponse create(SalaryPaymentRequest req, UUID farmId,
                                        UUID actorUserId, Currency displayCurrency) {
        Personnel p = helper.loadPersonnel(req.getPersonnelId(), farmId);
        if (Boolean.TRUE.equals(p.getIsFarmOwner())) {
            throw new BusinessException("The farm owner cannot be paid a salary here.");
        }
        if (helper.isAdminPersonnel(p)) {
            throw new BusinessException("Admin users cannot receive a salary.");
        }
        validator.validate(p.getStatus() != null ? p.getStatus().name() : null);

        ExpenseResponse expense = expenseService.createDirect(
                helper.buildExpenseRequestForActive(p, req, farmId), farmId, actorUserId);

        SalaryPayment sp = SalaryPayment.builder()
                .farmId(farmId)
                .personnelId(p.getId())
                .amount(req.getAmount())
                .currency(Currency.XAF)
                .paymentDate(req.getPaymentDate())
                .status(SalaryPaymentStatus.PROCESSED)
                .paymentReference(referenceGenerator.generate())
                .expenseId(expense.getId())
                .paidByUserId(actorUserId)
                .build();

        try {
            SalaryPayment saved = salaryRepository.saveAndFlush(sp);
            log.info("Salary {} paid for personnel {} — expense {}",
                    saved.getId(), p.getId(), expense.getId());
            return enrich(mapper.toResponse(saved), displayCurrency);
        } catch (DataIntegrityViolationException e) {
            if (helper.isUniqueReferenceViolation(e)) {
                throw new BusinessException(
                        "Payment reference collision — please retry the request.");
            }
            throw e;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SalaryPaymentResponse> list(UUID farmId, UUID personnelId,
                                            Pageable pageable, Currency displayCurrency) {
        Page<SalaryPayment> page = personnelId != null
                ? salaryRepository.findByFarmIdAndPersonnelId(farmId, personnelId, pageable)
                : salaryRepository.findByFarmId(farmId, pageable);
        return page.map(sp -> enrich(mapper.toResponse(sp), displayCurrency));
    }

    @Override
    @Transactional(readOnly = true)
    public SalaryPaymentResponse get(UUID id, UUID farmId, Currency displayCurrency) {
        return enrich(mapper.toResponse(helper.load(id, farmId)), displayCurrency);
    }

    @Override
    @Transactional
    public void delete(UUID id, UUID farmId) {
        SalaryPayment sp = helper.load(id, farmId);
        UUID expenseId = sp.getExpenseId();
        salaryRepository.delete(sp);
        if (expenseId != null) helper.deleteExpense(expenseId);
        log.info("Hard-deleted salary payment {} and linked expense {}", id, expenseId);
    }

    @Override
    @Transactional(readOnly = true)
    public SalaryReceiptResponse getReceipt(UUID id, UUID farmId, Currency displayCurrency) {
        SalaryReceiptResponse base = receiptCalculator.build(helper.loadReceiptData(id, farmId));
        return enrichReceipt(base, displayCurrency);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] getReceiptPdf(UUID id, UUID farmId, Currency displayCurrency) {
        return pdfReceiptService.generate(getReceipt(id, farmId, displayCurrency));
    }

    @Override
    public SalaryBulkUploadResponse bulkUpload(MultipartFile file, UUID farmId, UUID userId, String email) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Excel file is required");
        }
        List<SalaryExcelParser.ParsedRow> rows;
        try { rows = excelParser.parse(file.getInputStream(), farmId); }
        catch (Exception e) {
            throw new IllegalArgumentException("Failed to read Excel file: " + e.getMessage(), e);
        }
        SalaryBulkUploadResponse response = new SalaryBulkUploadResponse();
        response.setTotalRows(rows.size());
        for (SalaryExcelParser.ParsedRow row : rows) {
            if (row.isError()) {
                response.setFailed(response.getFailed() + 1);
                response.getResults().add(new SalaryBulkUploadResponse.RowResult(
                        row.rowNumber(), null, "FAILED", row.error()));
                continue;
            }
            UUID submissionId = UUID.randomUUID();
            try {
                String payload = objectMapper.writeValueAsString(row.request());
                salaryProducer.publish(new SalarySubmissionEvent(
                        submissionId, farmId, userId, email, payload, LocalDateTime.now()));
                response.setQueued(response.getQueued() + 1);
                response.getResults().add(new SalaryBulkUploadResponse.RowResult(
                        row.rowNumber(), submissionId, "QUEUED", null));
            } catch (Exception e) {
                response.setFailed(response.getFailed() + 1);
                response.getResults().add(new SalaryBulkUploadResponse.RowResult(
                        row.rowNumber(), null, "FAILED", e.getMessage()));
            }
        }
        log.info("Bulk salary upload for farm {}: total={}, queued={}, failed={}",
                farmId, response.getTotalRows(), response.getQueued(), response.getFailed());
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<StagedSalaryResponse> listStaging(UUID farmId, String status, Pageable pageable) {
        Page<StagedSalary> page;
        if (status != null && !status.isBlank()) {
            StagedSalaryStatus parsed;
            try { parsed = StagedSalaryStatus.valueOf(status.trim().toUpperCase()); }
            catch (IllegalArgumentException e) {
                throw new BusinessException("Invalid staging status filter: " + status);
            }
            page = stagedRepo.findByFarmIdAndStatus(farmId, parsed, pageable);
        } else {
            page = stagedRepo.findByFarmId(farmId, pageable);
        }
        return page.map(s -> new StagedSalaryResponse(
                s.getId(), s.getFarmId(), s.getStatus().name(),
                s.getValidationErrors(), s.getPayloadJson(),
                s.getSubmittedByUserId(), s.getSubmittedByEmail(),
                s.getSubmittedAt(), s.getLastAttemptAt(), s.getNextRetryAt(),
                s.getProcessedAt(), s.getMovedSalaryId(), s.getRetryCount()));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Long> stagingStats(UUID farmId) {
        Map<String, Long> out = new LinkedHashMap<>();
        for (StagedSalaryStatus s : StagedSalaryStatus.values()) {
            out.put(s.name(), stagedRepo.countByFarmIdAndStatus(farmId, s));
        }
        return out;
    }

    private SalaryPaymentResponse enrich(SalaryPaymentResponse base, Currency displayCurrency) {
        Currency original = base.getCurrency() != null ? base.getCurrency() : Currency.XAF;
        Currency target = displayCurrency != null ? displayCurrency : original;

        CurrencyConversionResult conv = conversionService.convert(
                base.getAmount(), original, target);

        base.setCurrency(original);
        base.setConvertedAmount(conv.convertedAmount());
        base.setDisplayCurrency(target);
        base.setExchangeRate(conv.exchangeRate());
        base.setExchangeRateDate(conv.exchangeRateDate());
        base.setConversionAvailable(conv.conversionAvailable());
        return base;
    }

    private SalaryReceiptResponse enrichReceipt(SalaryReceiptResponse base, Currency displayCurrency) {
        Currency original = base.getCurrency() != null ? base.getCurrency() : Currency.XAF;
        Currency target = displayCurrency != null ? displayCurrency : original;

        CurrencyConversionResult conv = conversionService.convert(
                base.getAmount(), original, target);

        base.setCurrency(original);
        base.setConvertedAmount(conv.convertedAmount());
        base.setDisplayCurrency(target);
        base.setExchangeRate(conv.exchangeRate());
        base.setExchangeRateDate(conv.exchangeRateDate());
        base.setConversionAvailable(conv.conversionAvailable());
        return base;
    }
}