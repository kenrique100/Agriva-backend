package com.agriva.payroll.scheduler;

import com.agriva.payroll.model.dto.requests.SalaryPaymentRequest;
import com.agriva.payroll.model.dto.response.SalaryPaymentResponse;
import com.agriva.payroll.model.entity.StagedSalary;
import com.agriva.payroll.model.enums.StagedSalaryStatus;
import com.agriva.payroll.repository.StagedSalaryRepository;
import com.agriva.payroll.service.SalaryService;
import com.agriva.personnel.repository.PersonnelRepository;
import com.agriva.shared.exception.InvestmentLimitExceededException;
import com.agriva.shared.exception.NoActiveInvestmentException;
import com.agriva.shared.lock.DistributedLockService;
import com.agriva.shared.models.enums.Currency;
import com.agriva.shared.utils.ValidationRules;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class StagedSalaryValidator {

    private static final int ERROR_FIELD_LIMIT = 1990;
    private static final Currency SYSTEM_DISPLAY_CURRENCY = Currency.XAF;

    private final StagedSalaryRepository stagedRepo;
    private final PersonnelRepository personnelRepo;
    private final SalaryService salaryService;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactionTemplate;
    private final DistributedLockService lock;

    private TransactionTemplate txNew;

    @Value("${agriva.salary.validator.batch-size:100}")
    private int batchSize;
    @Value("${agriva.salary.validator.max-attempts:4}")
    private int maxAttempts;
    @Value("${agriva.salary.validator.retry-delay-minutes:1}")
    private long retryDelayMinutes;

    @PostConstruct
    void initTxNew() {
        this.txNew = new TransactionTemplate(transactionTemplate.getTransactionManager());
        this.txNew.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Scheduled(cron = "${agriva.salary.validator.cron:0 * * * * *}")
    public void processStagedSalaries() {
        lock.runIfLocked("staged-salary-processor", Duration.ofSeconds(55), () -> {
            List<StagedSalary> due = stagedRepo.findDueForProcessing(
                    LocalDateTime.now(),
                    StagedSalaryStatus.PENDING,
                    StagedSalaryStatus.RETRYING,
                    PageRequest.of(0, batchSize));
            if (due.isEmpty()) return null;
            log.info("StagedSalaryValidator: {} row(s) due", due.size());
            for (StagedSalary staged : due) {
                processOne(staged.getId());
            }
            return null;
        });
    }

    private void processOne(UUID stagedId) {
        LocalDateTime now = LocalDateTime.now();

        SalaryPaymentResponse created = null;
        String failureMessage = null;
        boolean terminal = false;

        try {
            created = txNew.execute(status -> attemptProcess(stagedId, now));
        } catch (ProcessingException e) {
            failureMessage = e.getMessage();
            terminal = e.terminal;
        } catch (NoActiveInvestmentException | InvestmentLimitExceededException e) {
            failureMessage = e.getMessage();
            terminal = true;
        } catch (Exception e) {
            log.error("Staged salary {} threw: {}", stagedId, e.getMessage(), e);
            failureMessage = "Processing error: " + e.getMessage();
        }

        if (created != null) {
            log.info("Staged salary {} MOVED -> salary {}", stagedId, created.getId());
        } else if (failureMessage != null) {
            persistFailureState(stagedId, failureMessage, terminal);
        }
    }

    private SalaryPaymentResponse attemptProcess(UUID stagedId, LocalDateTime now) {
        StagedSalary staged = stagedRepo.findDueByIdForUpdate(
                        stagedId, now, StagedSalaryStatus.PENDING, StagedSalaryStatus.RETRYING)
                .stream().findFirst().orElse(null);
        if (staged == null) return null;

        staged.setLastAttemptAt(now);

        SalaryPaymentRequest req;
        try {
            req = objectMapper.readValue(staged.getPayloadJson(), SalaryPaymentRequest.class);
        } catch (Exception e) {
            throw new ProcessingException("Processing error: " + e.getMessage(), false);
        }

        String error = ValidationRules.salaryPayableError(
                personnelRepo,
                req.getPersonnelId(), staged.getFarmId(),
                req.getAmount(), req.getPaymentDate(), req.getNotes());
        if (error != null) {
            throw new ProcessingException(error, false);
        }

        SalaryPaymentResponse resp = salaryService.create(
                req, staged.getFarmId(), staged.getSubmittedByUserId(),
                SYSTEM_DISPLAY_CURRENCY);

        staged.setStatus(StagedSalaryStatus.MOVED);
        staged.setMovedSalaryId(resp.getId());
        staged.setProcessedAt(LocalDateTime.now());
        staged.setNextRetryAt(null);
        staged.setValidationErrors(null);
        stagedRepo.save(staged);

        return resp;
    }

    private void persistFailureState(UUID stagedId, String message, boolean terminal) {
        try {
            txNew.execute(status -> {
                StagedSalary staged = stagedRepo.findAllByEventId(stagedId).stream()
                        .findFirst().orElse(null);
                if (staged == null) return null;

                int attempt = (staged.getRetryCount() == null ? 0 : staged.getRetryCount()) + 1;
                staged.setRetryCount(attempt);
                staged.setValidationErrors(truncate(message));

                if (terminal || attempt >= maxAttempts) {
                    staged.setStatus(StagedSalaryStatus.FAILED);
                    staged.setProcessedAt(LocalDateTime.now());
                    staged.setNextRetryAt(null);
                    log.warn("Staged salary {} FAILED after {} attempt(s): {}",
                            stagedId, attempt, message);
                } else {
                    staged.setStatus(StagedSalaryStatus.RETRYING);
                    staged.setNextRetryAt(LocalDateTime.now().plusMinutes(retryDelayMinutes));
                    log.warn("Staged salary {} RETRY {}/{} — {}",
                            stagedId, attempt, maxAttempts, message);
                }
                stagedRepo.save(staged);
                return null;
            });
        } catch (Exception e) {
            log.error("Failed to persist staged salary {} failure state: {}",
                    stagedId, e.getMessage(), e);
        }
    }

    private static class ProcessingException extends RuntimeException {
        final boolean terminal;
        ProcessingException(String message, boolean terminal) {
            super(message);
            this.terminal = terminal;
        }
    }

    private static String truncate(String s) {
        if (s == null) return null;
        return s.length() <= ERROR_FIELD_LIMIT ? s : s.substring(0, ERROR_FIELD_LIMIT);
    }
}