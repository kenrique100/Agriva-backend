package com.agriva.payroll.utils;

import com.agriva.farming.model.entity.Farm;
import com.agriva.farming.repository.FarmRepository;
import com.agriva.finance.model.entity.Expense;
import com.agriva.finance.model.entity.Investment;
import com.agriva.finance.model.enums.ExpenseCategory;
import com.agriva.finance.model.dto.request.ExpenseRequest;
import com.agriva.finance.repository.ExpenseRepository;
import com.agriva.finance.repository.InvestmentRepository;
import com.agriva.identity.repository.AuthRepository;
import com.agriva.payroll.model.dto.requests.SalaryPaymentRequest;
import com.agriva.payroll.model.entity.SalaryPayment;
import com.agriva.payroll.repository.SalaryPaymentRepository;
import com.agriva.personnel.models.entity.Personnel;
import com.agriva.personnel.repository.PersonnelRepository;
import com.agriva.shared.exception.NoActiveInvestmentException;
import com.agriva.shared.exception.PersonnelNotFoundException;
import com.agriva.shared.exception.SalaryPaymentNotFoundException;
import com.agriva.shared.models.enums.Currency;
import com.agriva.shared.security.RoleConstants;
import com.agriva.task.model.entity.Task;
import com.agriva.task.model.enums.TaskStatus;
import com.agriva.task.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class SalaryHelper {

    private final SalaryPaymentRepository salaryRepository;
    private final PersonnelRepository personnelRepository;
    private final FarmRepository farmRepository;
    private final ExpenseRepository expenseRepository;
    private final InvestmentRepository investmentRepository;
    private final TaskRepository taskRepository;
    private final AuthRepository authRepository;

    public SalaryPayment load(UUID id, UUID farmId) {
        return salaryRepository.findByIdAndFarmId(id, farmId)
                .orElseThrow(() -> new SalaryPaymentNotFoundException(
                        "Salary payment not found with ID: " + id));
    }

    public Personnel loadPersonnel(UUID personnelId, UUID farmId) {
        return personnelRepository.findByIdAndFarmIdLive(personnelId, farmId)
                .orElseThrow(() -> new PersonnelNotFoundException(
                        "Personnel not found with ID: " + personnelId));
    }

    public boolean isAdminPersonnel(Personnel p) {
        if (p == null || p.getUserId() == null) return false;
        return authRepository.findByIdLive(p.getUserId())
                .map(u -> RoleConstants.ADMIN.equals(u.getRole()))
                .orElse(false);
    }

    public ExpenseRequest buildExpenseRequestForActive(Personnel p, SalaryPaymentRequest req, UUID farmId) {
        Investment active = investmentRepository.findFirstByFarmIdAndActiveTrue(farmId)
                .orElseThrow(() -> new NoActiveInvestmentException(
                        "No active investment for this farm. Activate an investment before paying salaries."));

        ExpenseRequest r = new ExpenseRequest();
        r.setReason("Salary — " + p.getName() + " — " + req.getPaymentDate());
        r.setExpenseDate(req.getPaymentDate());
        r.setQtyPurchased(1);
        r.setAmountPaid(req.getAmount());
        r.setExpectedAmount(req.getAmount());
        r.setCategory(ExpenseCategory.LABOR_WAGES);
        r.setCurrency(active.getCurrency());
        return r;
    }

    public void deleteExpense(UUID expenseId) {
        expenseRepository.findById(expenseId).ifPresent(expenseRepository::delete);
    }

    public boolean isUniqueReferenceViolation(DataIntegrityViolationException e) {
        Throwable cause = e.getMostSpecificCause();
        String msg = cause.getMessage();
        return msg != null && msg.contains("ux_salary_payments_ref");
    }

    public ReceiptData loadReceiptData(UUID salaryId, UUID farmId) {
        SalaryPayment sp = load(salaryId, farmId);
        Personnel p = loadPersonnel(sp.getPersonnelId(), farmId);

        Farm farm = farmRepository.findById(farmId).orElse(null);
        String farmName = farm != null ? farm.getName() : "Agriva Farm";

        String managerName = "Farm Manager";
        if (farm != null && farm.getMasterId() != null) {
            managerName = personnelRepository.findByUserIdLive(farm.getMasterId())
                    .map(Personnel::getName).orElse(managerName);
        }

        Currency currency = Currency.XAF;
        if (sp.getExpenseId() != null) {
            Currency fromExpense = expenseRepository.findById(sp.getExpenseId())
                    .map(Expense::getCurrency).orElse(null);
            if (fromExpense != null) currency = fromExpense;
        }

        LocalDate periodEnd = sp.getPaymentDate();
        LocalDate periodStart = periodEnd.minusDays(30);

        List<Task> tasks = taskRepository.findByPersonnelIdAndStatusAndValidationTimeBetween(
                p.getId(),
                TaskStatus.COMPLETED,
                periodStart.atStartOfDay(),
                periodEnd.atTime(23, 59, 59));

        return new ReceiptData(sp, p, farmName, managerName, currency, tasks, periodStart, periodEnd);
    }

    public record ReceiptData(
            SalaryPayment payment,
            Personnel personnel,
            String farmName,
            String managerName,
            Currency currency,
            List<Task> tasks,
            LocalDate periodStart,
            LocalDate periodEnd) {}
}