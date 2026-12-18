package com.agriva.finance.service.impl;

import com.agriva.finance.kafka.producer.IncomeProducer;
import com.agriva.finance.mapper.IncomeMapper;
import com.agriva.finance.model.dto.request.IncomeRequest;
import com.agriva.finance.model.dto.request.IncomeSubmissionEvent;
import com.agriva.finance.model.dto.response.IncomeResponse;
import com.agriva.finance.model.dto.response.IncomeStagingResponse;
import com.agriva.finance.model.dto.response.IncomeStatsResponse;
import com.agriva.finance.model.dto.response.IncomeSubmissionAck;
import com.agriva.finance.model.entity.Income;
import com.agriva.finance.model.entity.StagedIncome;
import com.agriva.finance.repository.IncomeRepository;
import com.agriva.finance.repository.StagedIncomeRepository;
import com.agriva.finance.service.IncomeService;
import com.agriva.finance.utils.FinanceCsvExporter;
import com.agriva.finance.utils.FinanceFarmValidator;
import com.agriva.finance.utils.FinanceStatusParser;
import com.agriva.finance.utils.IncomeExcelParser;
import com.agriva.identity.port.FinanceUserLookupPort;
import com.agriva.shared.currency.CurrencyConversionResult;
import com.agriva.shared.currency.CurrencyConversionService;
import com.agriva.shared.exception.DuplicateIncomeException;
import com.agriva.shared.exception.IncomeNotFoundException;
import com.agriva.shared.exception.ResourceNotFoundException;
import com.agriva.shared.models.dto.BatchStatusResponse;
import com.agriva.shared.models.dto.BatchUploadResponse;
import com.agriva.shared.models.dto.CursorPageResponse;
import com.agriva.shared.models.enums.Currency;
import com.agriva.shared.models.enums.StagedStatus;
import com.agriva.shared.models.ref.UserRef;
import com.agriva.shared.utils.BatchParsedRow;
import com.agriva.shared.utils.CursorCodec;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.PrintWriter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class IncomeServiceImpl implements IncomeService {

    private final IncomeRepository incomeRepo;
    private final StagedIncomeRepository stagedRepo;
    private final FinanceUserLookupPort userLookupPort;
    private final IncomeProducer incomeProducer;
    private final IncomeExcelParser excelParser;
    private final IncomeMapper mapper;
    private final ObjectMapper objectMapper;
    private final FinanceCsvExporter csvExporter;
    private final FinanceFarmValidator farmValidator;
    private final CurrencyConversionService conversionService;

    @Override
    public IncomeSubmissionAck submitIncome(IncomeRequest request, UUID farmId, UUID userId, String email) {
        farmValidator.validateTransactionBelongsToFarm(request.getTransactionId(), farmId);
        farmValidator.validatePondBelongsToFarm(request.getPondId(), farmId);
        farmValidator.validateSourcePair(request.getSourceType(), request.getSourceId());

        UUID submissionId = UUID.randomUUID();
        IncomeSubmissionEvent event = new IncomeSubmissionEvent(
                submissionId, farmId, userId, email, serialize(request),
                LocalDateTime.now(), null, null);
        incomeProducer.publish(event);
        log.info("Income submission {} queued for farm {}", submissionId, farmId);
        return new IncomeSubmissionAck(submissionId, farmId, "QUEUED", LocalDateTime.now());
    }

    @Override
    @Transactional
    public IncomeResponse createDirect(IncomeRequest request, UUID farmId, UUID userId) {
        farmValidator.validateTransactionBelongsToFarm(request.getTransactionId(), farmId);
        farmValidator.validatePondBelongsToFarm(request.getPondId(), farmId);
        farmValidator.validateSourcePair(request.getSourceType(), request.getSourceId());

        BigDecimal expected = request.getExpectedAmount() != null
                ? request.getExpectedAmount() : request.getAmountReceived();

        Income income = Income.builder()
                .farmId(farmId)
                .transactionId(request.getTransactionId())
                .pondId(request.getPondId())
                .reason(request.getReason())
                .quantity(request.getQuantity())
                .amountReceived(request.getAmountReceived())
                .expectedAmount(expected)
                .receipt(request.getReceipt())
                .currency(request.getCurrency())
                .category(request.getCategory())
                .incomeDate(request.getIncomeDate())
                .createdByUserId(userId)
                .sourceType(request.getSourceType())
                .sourceId(request.getSourceId())
                .customerName(request.getCustomerName())
                .unitPrice(request.getUnitPrice())
                .quantityUnit(request.getQuantityUnit())
                .quantityWeightKg(request.getQuantityWeightKg())
                .build();

        income.calculateDueBalance();
        Income saved = incomeRepo.save(income);
        log.info("Income {} created directly for farm {}", saved.getId(), farmId);
        Currency target = conversionService.getPreferredCurrency(userId);
        return mapper.toResponse(saved, lookupUsers(List.of(saved)), target);
    }

    @Override
    @Transactional
    public IncomeResponse createLinked(IncomeRequest request, UUID farmId, UUID userId) {
        if (request.getSourceType() != null && request.getSourceId() != null) {
            var existing = incomeRepo.findByFarmIdAndSourceTypeAndSourceIdAndDeletedAtIsNull(
                    farmId, request.getSourceType(), request.getSourceId());
            if (existing.isPresent()) {
                Currency target = conversionService.getPreferredCurrency(userId);
                return mapper.toResponse(existing.get(), lookupUsers(List.of(existing.get())), target);
            }
        }
        try {
            return createDirect(request, farmId, userId);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            return incomeRepo.findByFarmIdAndSourceTypeAndSourceIdAndDeletedAtIsNull(
                            farmId, request.getSourceType(), request.getSourceId())
                    .map(existing -> mapper.toResponse(existing,
                            lookupUsers(List.of(existing)),
                            conversionService.getPreferredCurrency(userId)))
                    .orElseThrow(() -> e);
        }
    }

    @Override
    public BatchUploadResponse bulkUpload(MultipartFile file, UUID farmId, UUID userId, String email) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Excel file is required");
        }
        List<BatchParsedRow<IncomeRequest>> rows;
        try {
            rows = excelParser.parse(file.getInputStream());
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to read Excel file: " + e.getMessage(), e);
        }

        UUID batchId = UUID.randomUUID();
        BatchUploadResponse response = new BatchUploadResponse();
        response.setBatchId(batchId);
        response.setTotalRows(rows.size());

        for (BatchParsedRow<IncomeRequest> row : rows) {
            if (row.isError()) {
                response.setFailed(response.getFailed() + 1);
                response.getResults().add(new BatchUploadResponse.RowResult(
                        row.rowNumber(), null, "FAILED", row.error()));
                continue;
            }
            UUID submissionId = UUID.randomUUID();
            incomeProducer.publish(new IncomeSubmissionEvent(
                    submissionId, farmId, userId, email,
                    serialize(row.request()), LocalDateTime.now(),
                    batchId, row.rowNumber()));
            response.setQueued(response.getQueued() + 1);
            response.getResults().add(new BatchUploadResponse.RowResult(
                    row.rowNumber(), submissionId, "QUEUED", null));
        }
        log.info("Bulk income upload {} for farm {}: total={}, queued={}, failed={}",
                batchId, farmId, response.getTotalRows(), response.getQueued(), response.getFailed());
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public BatchStatusResponse bulkStatus(UUID batchId, UUID farmId) {
        List<StagedIncome> staged = stagedRepo.findByFarmIdAndBatchIdOrderByRowNumberAsc(farmId, batchId);
        if (staged.isEmpty()) {
            throw new ResourceNotFoundException("Batch not found: " + batchId);
        }
        int pending = 0, moved = 0, failed = 0;
        List<BatchStatusResponse.FailedRow> failedRows = new ArrayList<>();
        for (StagedIncome s : staged) {
            switch (s.getStatus()) {
                case PENDING, RETRYING -> pending++;
                case MOVED -> moved++;
                case FAILED -> {
                    failed++;
                    failedRows.add(new BatchStatusResponse.FailedRow(
                            s.getRowNumber(), s.getId(), s.getValidationErrors()));
                }
            }
        }
        return BatchStatusResponse.builder()
                .batchId(batchId)
                .total(staged.size())
                .pending(pending)
                .moved(moved)
                .failed(failed)
                .failedRows(failedRows.isEmpty() ? null : failedRows)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<IncomeResponse> listIncomeFiltered(UUID farmId, UUID pondId, String sourceType, Pageable pageable, Currency displayCurrency) {
        Page<Income> page = incomeRepo.findFilteredLive(farmId, pondId, sourceType, pageable);
        Map<UUID, UserRef> users = lookupUsers(page.getContent());
        Currency target = displayCurrency != null ? displayCurrency : Currency.XAF;
        return page.map(i -> mapper.toResponse(i, users, target));
    }

    @Override
    @Transactional(readOnly = true)
    public IncomeResponse getIncome(UUID id, UUID farmId, Currency displayCurrency) {
        Income income = incomeRepo.findByIdAndFarmIdLive(id, farmId)
                .orElseThrow(() -> new IncomeNotFoundException("Income not found with ID: " + id));
        Currency target = displayCurrency != null ? displayCurrency : Currency.XAF;
        return mapper.toResponse(income, lookupUsers(List.of(income)), target);
    }

    @Override
    @Transactional
    public IncomeResponse updateIncome(UUID id, IncomeRequest request, UUID farmId, Currency displayCurrency) {
        Income income = incomeRepo.findByIdAndFarmIdLive(id, farmId)
                .orElseThrow(() -> new IncomeNotFoundException("Income not found with ID: " + id));

        if (incomeRepo.existsByFarmIdAndAmountReceivedAndIncomeDateAndReasonLive(
                farmId, request.getAmountReceived(), request.getIncomeDate(), request.getReason())
                && !(income.getAmountReceived().compareTo(request.getAmountReceived()) == 0
                && income.getIncomeDate().equals(request.getIncomeDate())
                && Objects.equals(income.getReason(), request.getReason()))) {
            throw new DuplicateIncomeException(
                    "Another income with the same amount, date and reason already exists");
        }

        BigDecimal expected = request.getExpectedAmount() != null
                ? request.getExpectedAmount() : request.getAmountReceived();

        income.setReason(request.getReason());
        income.setQuantity(request.getQuantity());
        income.setAmountReceived(request.getAmountReceived());
        income.setExpectedAmount(expected);
        income.setReceipt(request.getReceipt());
        income.setCurrency(request.getCurrency());
        income.setCategory(request.getCategory());
        income.setIncomeDate(request.getIncomeDate());
        income.setTransactionId(request.getTransactionId());
        income.setPondId(request.getPondId());
        income.setSourceType(request.getSourceType());
        income.setSourceId(request.getSourceId());
        income.setCustomerName(request.getCustomerName());
        income.setUnitPrice(request.getUnitPrice());
        income.setQuantityUnit(request.getQuantityUnit());
        income.setQuantityWeightKg(request.getQuantityWeightKg());
        income.calculateDueBalance();

        Income saved = incomeRepo.save(income);
        log.info("Income {} updated for farm {}", id, farmId);
        Currency target = displayCurrency != null ? displayCurrency : Currency.XAF;
        return mapper.toResponse(saved, lookupUsers(List.of(saved)), target);
    }

    @Override
    @Transactional
    public void deleteIncome(UUID id, UUID farmId) {
        Income income = incomeRepo.findByIdAndFarmIdLive(id, farmId)
                .orElseThrow(() -> new IncomeNotFoundException("Income not found with ID: " + id));
        income.markDeleted(LocalDateTime.now());
        incomeRepo.save(income);
        log.info("Soft-deleted income {} from farm {}", id, farmId);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<IncomeStagingResponse> listStaging(UUID farmId, String status, Pageable pageable) {
        StagedStatus parsed = FinanceStatusParser.parseStagedStatus(status);
        Page<StagedIncome> page = (parsed == null)
                ? stagedRepo.findByFarmId(farmId, pageable)
                : stagedRepo.findByFarmIdAndStatus(farmId, parsed, pageable);
        return page.map(mapper::toStaging);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Long> stagingStats(UUID farmId) {
        Map<String, Long> out = new LinkedHashMap<>();
        for (StagedStatus s : StagedStatus.values()) {
            out.put(s.name(), stagedRepo.countByFarmIdAndStatus(farmId, s));
        }
        return out;
    }

    @Override
    @Transactional(readOnly = true)
    public IncomeStatsResponse getStats(UUID farmId, Currency displayCurrency) {
        BigDecimal received = incomeRepo.sumAmountReceivedByFarmId(farmId);
        BigDecimal expected = incomeRepo.sumExpectedAmountByFarmId(farmId);
        BigDecimal due = incomeRepo.sumDueBalanceByFarmId(farmId);
        long records = incomeRepo.countByFarmId(farmId);

        Currency target = displayCurrency != null ? displayCurrency : Currency.XAF;
        BigDecimal receivedVal = received != null ? received : BigDecimal.ZERO;
        BigDecimal expectedVal = expected != null ? expected : BigDecimal.ZERO;
        BigDecimal dueVal = due != null ? due : BigDecimal.ZERO;
        CurrencyConversionResult receivedConv = conversionService.convert(receivedVal, Currency.XAF, target);
        CurrencyConversionResult expectedConv = conversionService.convert(expectedVal, Currency.XAF, target);
        CurrencyConversionResult dueConv = conversionService.convert(dueVal, Currency.XAF, target);

        return IncomeStatsResponse.builder()
                .totalAmountReceived(receivedVal)
                .totalExpectedAmount(expectedVal)
                .totalDueBalance(dueVal)
                .totalRecords(records)
                .displayCurrency(target.name())
                .convertedTotalAmountReceived(receivedConv.convertedAmount())
                .convertedTotalExpectedAmount(expectedConv.convertedAmount())
                .convertedTotalDueBalance(dueConv.convertedAmount())
                .conversionAvailable(Boolean.TRUE.equals(receivedConv.conversionAvailable())
                        && Boolean.TRUE.equals(expectedConv.conversionAvailable())
                        && Boolean.TRUE.equals(dueConv.conversionAvailable()))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CursorPageResponse<IncomeResponse> listIncomeByCursorFiltered(
            UUID farmId, UUID pondId, String sourceType, String cursor, int size, Currency displayCurrency) {
        int cappedSize = Math.clamp(size, 1, 10);
        Pageable limit = PageRequest.of(0, cappedSize + 1);

        LocalDate cursorDate = null;
        UUID cursorId = null;
        if (cursor != null && !cursor.isBlank()) {
            CursorCodec.Decoded d = CursorCodec.decodeDate(cursor);
            cursorDate = d.asDate();
            cursorId = d.id();
        }

        List<Income> rows = incomeRepo.findFilteredCursor(farmId, pondId, sourceType, cursorDate, cursorId, limit);

        boolean hasNext = rows.size() > cappedSize;
        List<Income> page = hasNext ? rows.subList(0, cappedSize) : rows;
        Map<UUID, UserRef> users = lookupUsers(page);
        Currency target = displayCurrency != null ? displayCurrency : Currency.XAF;
        List<IncomeResponse> dtos = page.stream().map(i -> mapper.toResponse(i, users, target)).toList();
        String nextCursor = hasNext
                ? CursorCodec.encode(page.get(page.size() - 1).getIncomeDate(),
                page.get(page.size() - 1).getId())
                : null;

        return new CursorPageResponse<>(dtos, nextCursor, hasNext, dtos.size());
    }

    @Override
    @Transactional(readOnly = true)
    public void exportToCsv(UUID farmId, PrintWriter writer, Currency displayCurrency) {
        List<Income> incomes = incomeRepo.findByFarmIdLive(farmId, Pageable.unpaged()).getContent();
        Map<UUID, UserRef> users = lookupUsers(incomes);
        Currency target = displayCurrency != null ? displayCurrency : Currency.XAF;

        writer.println("ID,Date,Reason,Category,Amount Received,Expected Amount,Due Balance,Currency,Display Currency,Converted Amount Received,Converted Expected Amount,Converted Due Balance,Qty Received,Pond ID,Created By,Receipt URL");
        for (Income i : incomes) {
            String createdBy = "N/A";
            if (i.getCreatedByUserId() != null) {
                UserRef ref = users.get(i.getCreatedByUserId());
                createdBy = ref != null ? ref.username() : "deleted-user";
            }
            CurrencyConversionResult receivedConv = conversionService.convert(i.getAmountReceived(), i.getCurrency(), target);
            CurrencyConversionResult expConv = conversionService.convert(i.getExpectedAmount(), i.getCurrency(), target);
            CurrencyConversionResult dueConv = conversionService.convert(i.getDueBalance(), i.getCurrency(), target);
            writer.printf("%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s%n",
                    i.getId(), i.getIncomeDate(),
                    csvExporter.escape(i.getReason()), i.getCategory(),
                    i.getAmountReceived(), i.getExpectedAmount(), i.getDueBalance(),
                    i.getCurrency(), target.name(),
                    receivedConv.convertedAmount(), expConv.convertedAmount(), dueConv.convertedAmount(),
                    i.getQuantity(),
                    i.getPondId() == null ? "" : i.getPondId(),
                    csvExporter.escape(createdBy), csvExporter.escape(i.getReceipt()));
        }
    }

    private String serialize(Object o) {
        try {
            return objectMapper.writeValueAsString(o);
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to serialize income payload", e);
        }
    }

    private Map<UUID, UserRef> lookupUsers(List<Income> incomes) {
        Set<UUID> userIds = incomes.stream()
                .map(Income::getCreatedByUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        return userLookupPort.findUsers(userIds);
    }
}