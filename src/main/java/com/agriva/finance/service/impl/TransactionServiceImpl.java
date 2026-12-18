package com.agriva.finance.service.impl;

import com.agriva.finance.model.dto.request.TransactionRequest;
import com.agriva.finance.model.dto.response.TransactionResponse;
import com.agriva.finance.model.dto.response.TransactionSummaryResponse;
import com.agriva.finance.model.entity.Income;
import com.agriva.finance.model.entity.Transaction;
import com.agriva.finance.model.enums.TransactionStatus;
import com.agriva.finance.repository.IncomeRepository;
import com.agriva.finance.repository.TransactionRepository;
import com.agriva.finance.service.TransactionService;
import com.agriva.finance.service.TransactionSummaryCalculator;
import com.agriva.finance.utils.FinanceCsvExporter;
import com.agriva.finance.utils.FinanceReferenceGenerator;
import com.agriva.identity.port.FinanceUserLookupPort;
import com.agriva.shared.currency.CurrencyConversionResult;
import com.agriva.shared.currency.CurrencyConversionService;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.TransactionNotFoundException;
import com.agriva.shared.models.enums.Currency;
import com.agriva.shared.models.ref.UserRef;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.PrintWriter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class TransactionServiceImpl implements TransactionService {

    private final TransactionRepository txRepo;
    private final IncomeRepository incomeRepo;
    private final FinanceUserLookupPort userLookupPort;
    private final FinanceReferenceGenerator refGenerator;
    private final TransactionSummaryCalculator summaryCalculator;
    private final FinanceCsvExporter csvExporter;
    private final CurrencyConversionService conversionService;

    @Override
    @Transactional
    public TransactionResponse create(TransactionRequest request, UUID farmId, UUID userId) {
        String ref = request.getTransactionRef();
        if (ref == null || ref.isBlank()) {
            ref = refGenerator.generate(farmId);
        } else if (txRepo.existsByFarmIdAndTransactionRefLive(farmId, ref)) {
            throw new BusinessException("Transaction ref already exists on this farm: " + ref);
        }

        Transaction tx = txRepo.save(Transaction.builder()
                .farmId(farmId)
                .transactionRef(ref)
                .occurredAt(request.getOccurredAt() != null ? request.getOccurredAt() : LocalDateTime.now())
                .status(TransactionStatus.DRAFT)
                .notes(request.getNotes())
                .createdByUserId(userId)
                .build());

        log.info("Transaction {} created for farm {}", tx.getTransactionRef(), farmId);
        Currency target = conversionService.getPreferredCurrency(userId);
        return enrichBatch(List.of(tx), target).get(0);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TransactionResponse> list(UUID farmId, Pageable pageable, Currency displayCurrency) {
        Page<Transaction> page = txRepo.findByFarmIdLive(farmId, pageable);
        Currency target = displayCurrency != null ? displayCurrency : Currency.XAF;
        List<TransactionResponse> enriched = enrichBatch(page.getContent(), target);
        return page.map(tx -> enriched.get(indexOf(page.getContent(), tx)));
    }

    @Override
    @Transactional(readOnly = true)
    public TransactionResponse get(UUID id, UUID farmId, Currency displayCurrency) {
        Currency target = displayCurrency != null ? displayCurrency : Currency.XAF;
        return enrichBatch(List.of(load(id, farmId)), target).get(0);
    }

    @Override
    @Transactional
    public TransactionResponse update(UUID id, TransactionRequest request, UUID farmId, Currency displayCurrency) {
        Transaction tx = load(id, farmId);

        if (request.getTransactionRef() != null && !request.getTransactionRef().equals(tx.getTransactionRef())) {
            if (txRepo.existsByFarmIdAndTransactionRefLive(farmId, request.getTransactionRef())) {
                throw new BusinessException("Transaction ref already exists on this farm: " + request.getTransactionRef());
            }
            tx.setTransactionRef(request.getTransactionRef());
        }
        if (request.getOccurredAt() != null) tx.setOccurredAt(request.getOccurredAt());
        if (request.getNotes() != null) tx.setNotes(request.getNotes());

        Transaction saved = txRepo.save(tx);
        Currency target = displayCurrency != null ? displayCurrency : Currency.XAF;
        return enrichBatch(List.of(saved), target).get(0);
    }

    @Override
    @Transactional
    public void delete(UUID id, UUID farmId) {
        Transaction tx = load(id, farmId);
        tx.markDeleted(LocalDateTime.now());
        txRepo.save(tx);
        log.info("Soft-deleted transaction {} from farm {}", tx.getTransactionRef(), farmId);
    }

    @Override
    @Transactional
    public TransactionResponse post(UUID id, UUID farmId) {
        Transaction tx = load(id, farmId);
        if (tx.getStatus() != TransactionStatus.DRAFT) {
            throw new BusinessException("Only DRAFT transactions can be posted (current status: " + tx.getStatus() + ")");
        }
        tx.markPosted();
        Transaction saved = txRepo.save(tx);
        log.info("Transaction {} POSTED for farm {}", saved.getTransactionRef(), farmId);
        return enrichBatch(List.of(saved), Currency.XAF).get(0);
    }

    @Override
    @Transactional
    public TransactionResponse voidTransaction(UUID id, UUID farmId) {
        Transaction tx = load(id, farmId);
        if (tx.getStatus() == TransactionStatus.VOID) {
            throw new BusinessException("Transaction is already voided");
        }
        tx.voidTransaction();
        Transaction saved = txRepo.save(tx);
        log.info("Transaction {} VOIDED for farm {}", saved.getTransactionRef(), farmId);
        return enrichBatch(List.of(saved), Currency.XAF).get(0);
    }

    @Override
    @Transactional(readOnly = true)
    public TransactionSummaryResponse summary(UUID id, UUID farmId, Currency displayCurrency) {
        Transaction tx = load(id, farmId);
        var t = summaryCalculator.forTransaction(tx.getId());
        BigDecimal net = t.netPosition();
        Currency target = displayCurrency != null ? displayCurrency : Currency.XAF;

        CurrencyConversionResult incomeConv = conversionService.convert(t.income(), Currency.XAF, target);
        CurrencyConversionResult expenseConv = conversionService.convert(t.expense(), Currency.XAF, target);
        CurrencyConversionResult investmentConv = conversionService.convert(t.investment(), Currency.XAF, target);
        CurrencyConversionResult netConv = conversionService.convert(net, Currency.XAF, target);

        BigDecimal netGain = net.signum() > 0 ? net : BigDecimal.ZERO;
        BigDecimal netLoss = net.signum() < 0 ? net.abs() : BigDecimal.ZERO;
        CurrencyConversionResult gainConv = conversionService.convert(netGain, Currency.XAF, target);
        CurrencyConversionResult lossConv = conversionService.convert(netLoss, Currency.XAF, target);

        return TransactionSummaryResponse.builder()
                .id(tx.getId())
                .transactionRef(tx.getTransactionRef())
                .status(tx.getStatus().name())
                .income(t.income())
                .expense(t.expense())
                .investment(t.investment())
                .netGain(netGain)
                .netLoss(netLoss)
                .netPosition(net)
                .displayCurrency(target.name())
                .convertedIncome(incomeConv.convertedAmount())
                .convertedExpense(expenseConv.convertedAmount())
                .convertedInvestment(investmentConv.convertedAmount())
                .convertedNetGain(gainConv.convertedAmount())
                .convertedNetLoss(lossConv.convertedAmount())
                .convertedNetPosition(netConv.convertedAmount())
                .exchangeRateDate(netConv.exchangeRateDate())
                .conversionAvailable(incomeConv.conversionAvailable()
                        && expenseConv.conversionAvailable()
                        && investmentConv.conversionAvailable()
                        && netConv.conversionAvailable())
                .build();
    }

    @Override
    @Transactional
    public int backfillFromIncome(UUID farmId, UUID userId) {
        List<Income> orphans = incomeRepo.findByFarmIdAndTransactionIdIsNull(farmId);
        if (orphans.isEmpty()) return 0;

        var byDate = orphans.stream().collect(Collectors.groupingBy(Income::getIncomeDate));
        int created = 0;
        for (var entry : byDate.entrySet()) {
            LocalDate date = entry.getKey();
            List<Income> group = entry.getValue();
            String ref = refGenerator.generateBackfillRef(farmId, date.atStartOfDay());

            Transaction tx = txRepo.save(Transaction.builder()
                    .farmId(farmId)
                    .transactionRef(ref)
                    .occurredAt(date.atStartOfDay())
                    .status(TransactionStatus.DRAFT)
                    .notes("Backfilled from income on " + date)
                    .createdByUserId(userId)
                    .build());

            group.forEach(inc -> inc.setTransactionId(tx.getId()));
            incomeRepo.saveAll(group);
            created++;
        }
        return created;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Long> getStats(UUID farmId) {
        Map<String, Long> stats = new HashMap<>();
        stats.put("total", txRepo.countByFarmId(farmId));
        stats.put("draft", txRepo.countByFarmIdAndStatus(farmId, TransactionStatus.DRAFT));
        stats.put("void", txRepo.countByFarmIdAndStatus(farmId, TransactionStatus.VOID));
        stats.put("posted", txRepo.countByFarmIdAndStatus(farmId, TransactionStatus.POSTED));
        return stats;
    }

    @Override
    @Transactional(readOnly = true)
    public void exportToCsv(UUID farmId, PrintWriter writer, Currency displayCurrency) {
        List<Transaction> txs = txRepo.findByFarmIdLive(farmId, Pageable.unpaged()).getContent();
        Currency target = displayCurrency != null ? displayCurrency : Currency.XAF;
        List<TransactionResponse> enriched = enrichBatch(txs, target);
        writer.println("Reference,Date,Status,Notes,Recorded By,Total Amount,Display Currency,Converted Total Amount");
        for (TransactionResponse dto : enriched) {
            writer.printf("%s,%s,%s,%s,%s,%s,%s,%s%n",
                    dto.getTransactionRef(), dto.getOccurredAt(), dto.getStatus(),
                    csvExporter.escape(dto.getNotes()),
                    csvExporter.escape(dto.getCreatedByUsername()),
                    dto.getTotalAmount(), dto.getDisplayCurrency(),
                    dto.getConvertedTotalAmount());
        }
    }

    private List<TransactionResponse> enrichBatch(List<Transaction> txs, Currency displayCurrency) {
        if (txs.isEmpty()) return List.of();
        List<UUID> txIds = txs.stream().map(Transaction::getId).toList();
        Map<UUID, TransactionSummaryCalculator.Totals> totals = summaryCalculator.forTransactions(txIds);

        Set<UUID> userIds = txs.stream()
                .map(Transaction::getCreatedByUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<UUID, UserRef> users = userLookupPort.findUsers(userIds);

        return txs.stream().map(tx -> {
            UserRef creator = tx.getCreatedByUserId() == null ? null : users.get(tx.getCreatedByUserId());
            String username = creator != null ? creator.username() : "deleted-user";
            String role = creator != null ? creator.role() : "N/A";
            var t = totals.getOrDefault(tx.getId(), new TransactionSummaryCalculator.Totals());
            CurrencyConversionResult conv = conversionService.convert(
                    t.total(), Currency.XAF, displayCurrency);
            return TransactionResponse.builder()
                    .id(tx.getId())
                    .farmId(tx.getFarmId())
                    .transactionRef(tx.getTransactionRef())
                    .occurredAt(tx.getOccurredAt())
                    .status(tx.getStatus().name())
                    .notes(tx.getNotes())
                    .createdByUserId(tx.getCreatedByUserId())
                    .createdByUsername(username)
                    .createdByRole(role)
                    .createdAt(tx.getCreatedAt())
                    .updatedAt(tx.getUpdatedAt())
                    .totalAmount(t.total())
                    .primaryType(t.primaryType())
                    .displayCurrency(displayCurrency.name())
                    .convertedTotalAmount(conv.convertedAmount())
                    .exchangeRate(conv.exchangeRate())
                    .exchangeRateDate(conv.exchangeRateDate())
                    .conversionAvailable(conv.conversionAvailable())
                    .build();
        }).toList();
    }

    private int indexOf(List<Transaction> list, Transaction target) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i) == target) return i;
        }
        return -1;
    }

    private Transaction load(UUID id, UUID farmId) {
        return txRepo.findByIdAndFarmIdLive(id, farmId)
                .orElseThrow(() -> new TransactionNotFoundException("Transaction not found with ID: " + id));
    }
}