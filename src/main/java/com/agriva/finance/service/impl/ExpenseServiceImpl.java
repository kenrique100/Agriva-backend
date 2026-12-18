package com.agriva.finance.service.impl;

import com.agriva.finance.kafka.producer.ExpenseProducer;
import com.agriva.finance.mapper.ExpenseMapper;
import com.agriva.finance.model.dto.request.ExpenseRequest;
import com.agriva.finance.model.dto.request.ExpenseSubmissionEvent;
import com.agriva.finance.model.dto.response.ExpenseResponse;
import com.agriva.finance.model.dto.response.ExpenseStagingResponse;
import com.agriva.finance.model.dto.response.ExpenseStatsResponse;
import com.agriva.finance.model.dto.response.ExpenseSubmissionAck;
import com.agriva.finance.model.entity.Expense;
import com.agriva.finance.model.entity.Investment;
import com.agriva.finance.model.entity.StagedExpense;
import com.agriva.finance.repository.ExpenseRepository;
import com.agriva.finance.repository.InvestmentRepository;
import com.agriva.finance.repository.StagedExpenseRepository;
import com.agriva.finance.service.ExpenseService;
import com.agriva.finance.utils.ExpenseExcelParser;
import com.agriva.finance.utils.FinanceCsvExporter;
import com.agriva.finance.utils.FinanceFarmValidator;
import com.agriva.finance.utils.FinanceStatusParser;
import com.agriva.finance.utils.InvestmentAssociationResolver;
import com.agriva.identity.port.FinanceUserLookupPort;
import com.agriva.shared.currency.CurrencyConversionResult;
import com.agriva.shared.currency.CurrencyConversionService;
import com.agriva.shared.exception.DuplicateExpenseException;
import com.agriva.shared.exception.ExpenseNotFoundException;
import com.agriva.shared.exception.InvestmentLimitExceededException;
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
public class ExpenseServiceImpl implements ExpenseService {

    private final ExpenseRepository expenseRepo;
    private final StagedExpenseRepository stagedRepo;
    private final InvestmentRepository investmentRepo;
    private final FinanceUserLookupPort userLookupPort;
    private final ExpenseProducer expenseProducer;
    private final ExpenseExcelParser excelParser;
    private final ExpenseMapper mapper;
    private final ObjectMapper objectMapper;
    private final InvestmentAssociationResolver investmentResolver;
    private final FinanceCsvExporter csvExporter;
    private final FinanceFarmValidator farmValidator;
    private final CurrencyConversionService conversionService;

    @Override
    public ExpenseSubmissionAck submitExpense(ExpenseRequest request, UUID farmId, UUID userId, String email) {
        farmValidator.validateTransactionBelongsToFarm(request.getTransactionId(), farmId);
        farmValidator.validatePondBelongsToFarm(request.getPondId(), farmId);
        farmValidator.validateSourcePair(request.getSourceType(), request.getSourceId());

        UUID submissionId = UUID.randomUUID();
        ExpenseSubmissionEvent event = new ExpenseSubmissionEvent(
                submissionId, farmId, userId, email, serialize(request),
                LocalDateTime.now(), null, null);
        expenseProducer.publish(event);
        log.info("Expense submission {} queued for farm {}", submissionId, farmId);
        return new ExpenseSubmissionAck(submissionId, farmId, "QUEUED", LocalDateTime.now());
    }

    @Override
    public BatchUploadResponse bulkUpload(MultipartFile file, UUID farmId, UUID userId, String email) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Excel file is required");
        }
        List<BatchParsedRow<ExpenseRequest>> rows;
        try {
            rows = excelParser.parse(file.getInputStream());
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to read Excel file: " + e.getMessage(), e);
        }

        UUID batchId = UUID.randomUUID();
        BatchUploadResponse response = new BatchUploadResponse();
        response.setBatchId(batchId);
        response.setTotalRows(rows.size());

        for (BatchParsedRow<ExpenseRequest> row : rows) {
            if (row.isError()) {
                response.setFailed(response.getFailed() + 1);
                response.getResults().add(new BatchUploadResponse.RowResult(
                        row.rowNumber(), null, "FAILED", row.error()));
                continue;
            }
            UUID submissionId = UUID.randomUUID();
            expenseProducer.publish(new ExpenseSubmissionEvent(
                    submissionId, farmId, userId, email,
                    serialize(row.request()), LocalDateTime.now(),
                    batchId, row.rowNumber()));
            response.setQueued(response.getQueued() + 1);
            response.getResults().add(new BatchUploadResponse.RowResult(
                    row.rowNumber(), submissionId, "QUEUED", null));
        }

        log.info("Bulk expense upload {} for farm {}: total={}, queued={}, failed={}",
                batchId, farmId, response.getTotalRows(), response.getQueued(), response.getFailed());
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public BatchStatusResponse bulkStatus(UUID batchId, UUID farmId) {
        List<StagedExpense> staged = stagedRepo.findByFarmIdAndBatchIdOrderByRowNumberAsc(farmId, batchId);
        if (staged.isEmpty()) {
            throw new ResourceNotFoundException("Batch not found: " + batchId);
        }

        int pending = 0, moved = 0, failed = 0;
        List<BatchStatusResponse.FailedRow> failedRows = new ArrayList<>();
        for (StagedExpense s : staged) {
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
    @Transactional
    public ExpenseResponse createDirect(ExpenseRequest request, UUID farmId, UUID userId) {
        return createDirectInternal(request, farmId, userId, null);
    }

    @Transactional
    public ExpenseResponse createDirectInternal(ExpenseRequest request, UUID farmId, UUID userId, Currency displayCurrency) {
        farmValidator.validateTransactionBelongsToFarm(request.getTransactionId(), farmId);
        farmValidator.validatePondBelongsToFarm(request.getPondId(), farmId);
        farmValidator.validateSourcePair(request.getSourceType(), request.getSourceId());

        UUID investmentId = investmentResolver.resolve(
                farmId, request.getAmountPaid(), request.getCurrency());

        BigDecimal expected = request.getExpectedAmount() != null
                ? request.getExpectedAmount() : request.getAmountPaid();

        Expense expense = Expense.builder()
                .farmId(farmId)
                .transactionId(request.getTransactionId())
                .pondId(request.getPondId())
                .investmentId(investmentId)
                .reason(request.getReason())
                .qtyPurchased(request.getQtyPurchased())
                .amountPaid(request.getAmountPaid())
                .expectedAmount(expected)
                .receipt(request.getReceipt())
                .currency(request.getCurrency())
                .category(request.getCategory())
                .expenseDate(request.getExpenseDate())
                .createdByUserId(userId)
                .sourceType(request.getSourceType())
                .sourceId(request.getSourceId())
                .supplier(request.getSupplier())
                .build();

        expense.calculateDueBalance();
        Expense saved = expenseRepo.save(expense);
        log.info("Expense {} created directly for farm {} (investment {})",
                saved.getId(), farmId, investmentId);
        Currency target = displayCurrency != null ? displayCurrency : conversionService.getPreferredCurrency(userId);
        return mapper.toResponse(saved, lookupUsers(List.of(saved)), target);
    }

    @Override
    @Transactional
    public ExpenseResponse createLinked(ExpenseRequest request, UUID farmId, UUID userId) {
        if (request.getSourceType() != null && request.getSourceId() != null) {
            var existing = expenseRepo.findByFarmIdAndSourceTypeAndSourceIdAndDeletedAtIsNull(
                    farmId, request.getSourceType(), request.getSourceId());
            if (existing.isPresent()) {
                Currency target = conversionService.getPreferredCurrency(userId);
                return mapper.toResponse(existing.get(), lookupUsers(List.of(existing.get())), target);
            }
        }
        try {
            return createDirect(request, farmId, userId);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            return expenseRepo.findByFarmIdAndSourceTypeAndSourceIdAndDeletedAtIsNull(
                            farmId, request.getSourceType(), request.getSourceId())
                    .map(existing -> mapper.toResponse(existing,
                            lookupUsers(List.of(existing)),
                            conversionService.getPreferredCurrency(userId)))
                    .orElseThrow(() -> e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ExpenseResponse> listExpenses(UUID farmId, Pageable pageable, Currency displayCurrency) {
        Page<Expense> page = expenseRepo.findByFarmIdLive(farmId, pageable);
        Map<UUID, UserRef> users = lookupUsers(page.getContent());
        Currency target = displayCurrency != null ? displayCurrency : Currency.XAF;
        return page.map(e -> mapper.toResponse(e, users, target));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ExpenseResponse> listExpensesFiltered(UUID farmId, UUID pondId, String sourceType, Pageable pageable, Currency displayCurrency) {
        Page<Expense> page = expenseRepo.findFilteredLive(farmId, pondId, sourceType, pageable);
        Map<UUID, UserRef> users = lookupUsers(page.getContent());
        Currency target = displayCurrency != null ? displayCurrency : Currency.XAF;
        return page.map(e -> mapper.toResponse(e, users, target));
    }

    @Override
    @Transactional(readOnly = true)
    public ExpenseResponse getExpense(UUID id, UUID farmId, Currency displayCurrency) {
        Expense expense = expenseRepo.findByIdAndFarmIdLive(id, farmId)
                .orElseThrow(() -> new ExpenseNotFoundException("Expense not found with ID: " + id));
        Currency target = displayCurrency != null ? displayCurrency : Currency.XAF;
        return mapper.toResponse(expense, lookupUsers(List.of(expense)), target);
    }

    @Override
    @Transactional
    public ExpenseResponse updateExpense(UUID id, ExpenseRequest request, UUID farmId, Currency displayCurrency) {
        Expense expense = expenseRepo.findByIdAndFarmIdLive(id, farmId)
                .orElseThrow(() -> new ExpenseNotFoundException("Expense not found with ID: " + id));

        if (expenseRepo.existsByFarmIdAndAmountPaidAndExpenseDateAndReasonLive(
                farmId, request.getAmountPaid(), request.getExpenseDate(), request.getReason())
                && !(expense.getAmountPaid().compareTo(request.getAmountPaid()) == 0
                && expense.getExpenseDate().equals(request.getExpenseDate())
                && Objects.equals(expense.getReason(), request.getReason()))) {
            throw new DuplicateExpenseException(
                    "Another expense with the same amount, date and reason already exists");
        }

        if (expense.getInvestmentId() != null) {
            Investment investment = investmentRepo.findByIdForUpdate(expense.getInvestmentId())
                    .orElse(null);
            if (investment != null) {
                BigDecimal spentExcluding = investmentRepo
                        .sumExpensesByInvestmentIdExcludingOrZero(investment.getId(), expense.getId());
                BigDecimal projected = spentExcluding.add(request.getAmountPaid());
                if (projected.compareTo(investment.getAmount()) > 0) {
                    BigDecimal remaining = investment.getAmount().subtract(spentExcluding);
                    throw new InvestmentLimitExceededException(String.format(
                            "Investment limit exceeded. Remaining balance: %s %s.",
                            remaining.toPlainString(), investment.getCurrency()));
                }
            }
        }

        expense.setReason(request.getReason());
        expense.setQtyPurchased(request.getQtyPurchased());
        expense.setAmountPaid(request.getAmountPaid());
        expense.setExpectedAmount(request.getExpectedAmount());
        expense.setReceipt(request.getReceipt());
        expense.setCurrency(request.getCurrency());
        expense.setCategory(request.getCategory());
        expense.setExpenseDate(request.getExpenseDate());
        expense.setTransactionId(request.getTransactionId());
        expense.setPondId(request.getPondId());
        expense.setSourceType(request.getSourceType());
        expense.setSourceId(request.getSourceId());
        expense.setSupplier(request.getSupplier());
        expense.calculateDueBalance();

        Expense saved = expenseRepo.save(expense);
        log.info("Expense {} updated for farm {}", id, farmId);
        Currency target = displayCurrency != null ? displayCurrency : Currency.XAF;
        return mapper.toResponse(saved, lookupUsers(List.of(saved)), target);
    }

    @Override
    @Transactional
    public void deleteExpense(UUID id, UUID farmId) {
        Expense expense = expenseRepo.findByIdAndFarmIdLive(id, farmId)
                .orElseThrow(() -> new ExpenseNotFoundException("Expense not found with ID: " + id));
        expense.markDeleted(LocalDateTime.now());
        expenseRepo.save(expense);
        log.info("Soft-deleted expense {} from farm {}", id, farmId);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ExpenseStagingResponse> listStaging(UUID farmId, String status, Pageable pageable) {
        StagedStatus parsed = FinanceStatusParser.parseStagedStatus(status);
        Page<StagedExpense> page = (parsed == null)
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
    public CursorPageResponse<ExpenseResponse> listExpensesByCursorFiltered(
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

        List<Expense> rows = expenseRepo.findFilteredCursor(farmId, pondId, sourceType, cursorDate, cursorId, limit);

        boolean hasNext = rows.size() > cappedSize;
        List<Expense> page = hasNext ? rows.subList(0, cappedSize) : rows;
        Map<UUID, UserRef> users = lookupUsers(page);
        Currency target = displayCurrency != null ? displayCurrency : Currency.XAF;
        List<ExpenseResponse> dtos = page.stream().map(e -> mapper.toResponse(e, users, target)).toList();
        String nextCursor = hasNext
                ? CursorCodec.encode(page.get(page.size() - 1).getExpenseDate(),
                page.get(page.size() - 1).getId())
                : null;

        return new CursorPageResponse<>(dtos, nextCursor, hasNext, dtos.size());
    }

    @Override
    @Transactional(readOnly = true)
    public ExpenseStatsResponse getStats(UUID farmId, Currency displayCurrency) {
        BigDecimal paid = expenseRepo.sumAmountPaidByFarmId(farmId);
        BigDecimal expected = expenseRepo.sumExpectedAmountByFarmId(farmId);
        BigDecimal due = expenseRepo.sumDueBalanceByFarmId(farmId);
        long records = expenseRepo.countByFarmId(farmId);

        Currency target = displayCurrency != null ? displayCurrency : Currency.XAF;
        BigDecimal paidVal = paid != null ? paid : BigDecimal.ZERO;
        BigDecimal expectedVal = expected != null ? expected : BigDecimal.ZERO;
        BigDecimal dueVal = due != null ? due : BigDecimal.ZERO;
        CurrencyConversionResult paidConv = conversionService.convert(paidVal, Currency.XAF, target);
        CurrencyConversionResult expectedConv = conversionService.convert(expectedVal, Currency.XAF, target);
        CurrencyConversionResult dueConv = conversionService.convert(dueVal, Currency.XAF, target);

        return ExpenseStatsResponse.builder()
                .totalAmountPaid(paidVal)
                .totalExpectedAmount(expectedVal)
                .totalDueBalance(dueVal)
                .totalRecords(records)
                .displayCurrency(target.name())
                .convertedTotalAmountPaid(paidConv.convertedAmount())
                .convertedTotalExpectedAmount(expectedConv.convertedAmount())
                .convertedTotalDueBalance(dueConv.convertedAmount())
                .conversionAvailable(Boolean.TRUE.equals(paidConv.conversionAvailable())
                        && Boolean.TRUE.equals(expectedConv.conversionAvailable())
                        && Boolean.TRUE.equals(dueConv.conversionAvailable()))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public void exportToCsv(UUID farmId, PrintWriter writer, Currency displayCurrency) {
        List<Expense> expenses = expenseRepo.findAllLiveByFarmId(farmId);
        Currency target = displayCurrency != null ? displayCurrency : Currency.XAF;
        writer.println("ID,Date,Reason,Category,Amount Paid,Expected Amount,Due Balance,Currency,Display Currency,Converted Amount Paid,Converted Expected Amount,Converted Due Balance,Qty Purchased,Pond ID,Created By,Receipt URL");

        Map<UUID, UserRef> users = lookupUsers(expenses);
        for (Expense e : expenses) {
            String createdBy = "N/A";
            if (e.getCreatedByUserId() != null) {
                UserRef ref = users.get(e.getCreatedByUserId());
                createdBy = ref != null ? ref.username() : "deleted-user";
            }
            CurrencyConversionResult paidConv = conversionService.convert(e.getAmountPaid(), e.getCurrency(), target);
            CurrencyConversionResult expConv = conversionService.convert(e.getExpectedAmount(), e.getCurrency(), target);
            CurrencyConversionResult dueConv = conversionService.convert(e.getDueBalance(), e.getCurrency(), target);
            writer.printf("%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s%n",
                    e.getId(), e.getExpenseDate(),
                    csvExporter.escape(e.getReason()), e.getCategory(),
                    e.getAmountPaid(), e.getExpectedAmount(), e.getDueBalance(),
                    e.getCurrency(), target.name(),
                    paidConv.convertedAmount(), expConv.convertedAmount(), dueConv.convertedAmount(),
                    e.getQtyPurchased(),
                    e.getPondId() == null ? "" : e.getPondId(),
                    csvExporter.escape(createdBy), csvExporter.escape(e.getReceipt()));
        }
    }

    private String serialize(Object o) {
        try {
            return objectMapper.writeValueAsString(o);
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to serialize expense payload", e);
        }
    }

    private Map<UUID, UserRef> lookupUsers(List<Expense> expenses) {
        Set<UUID> userIds = expenses.stream()
                .map(Expense::getCreatedByUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        return userLookupPort.findUsers(userIds);
    }
}