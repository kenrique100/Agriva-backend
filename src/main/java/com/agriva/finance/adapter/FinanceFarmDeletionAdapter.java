package com.agriva.finance.adapter;

import com.agriva.file.service.FileStorageService;
import com.agriva.finance.repository.ExpenseRepository;
import com.agriva.finance.repository.IncomeRepository;
import com.agriva.finance.repository.InvestmentRepository;
import com.agriva.finance.repository.StagedExpenseRepository;
import com.agriva.finance.repository.StagedIncomeRepository;
import com.agriva.finance.repository.TransactionRepository;
import com.agriva.identity.port.FarmDeletionPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class FinanceFarmDeletionAdapter implements FarmDeletionPort {

    private final IncomeRepository incomeRepo;
    private final ExpenseRepository expenseRepo;
    private final InvestmentRepository investmentRepo;
    private final TransactionRepository transactionRepo;
    private final StagedIncomeRepository stagedIncomeRepo;
    private final StagedExpenseRepository stagedExpenseRepo;
    private final FileStorageService fileStorageService;

    @Override
    @Transactional
    public void deleteFarmData(UUID farmId) {
        deleteFarmFiles(farmId);

        stagedIncomeRepo.deleteByFarmId(farmId);
        stagedExpenseRepo.deleteByFarmId(farmId);

        LocalDateTime now = LocalDateTime.now();
        int incomes = incomeRepo.softDeleteByFarmId(farmId, now);
        int expenses = expenseRepo.softDeleteByFarmId(farmId, now);
        int investments = investmentRepo.softDeleteByFarmId(farmId, now);
        int transactions = transactionRepo.softDeleteByFarmId(farmId, now);

        log.info("Finance cleanup for farm {}: {} incomes, {} expenses, {} investments, {} transactions",
                farmId, incomes, expenses, investments, transactions);
    }

    private void deleteFarmFiles(UUID farmId) {
        for (String receipt : incomeRepo.findReceiptsByFarmId(farmId)) {
            try { fileStorageService.delete(receipt); }
            catch (Exception e) { log.warn("Failed to delete income receipt {}: {}", receipt, e.getMessage()); }
        }
        for (String receipt : expenseRepo.findReceiptsByFarmId(farmId)) {
            try { fileStorageService.delete(receipt); }
            catch (Exception e) { log.warn("Failed to delete expense receipt {}: {}", receipt, e.getMessage()); }
        }
    }
}