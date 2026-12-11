package com.agriva.finance.scheduler;

import com.agriva.shared.lock.DistributedLockService;
import com.agriva.shared.models.entity.StagedSubmission;
import com.agriva.shared.models.enums.StagedStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
public abstract class AbstractStagedProcessor<S extends StagedSubmission, R> {

    private static final int ERROR_FIELD_LIMIT = 1990;
    private static final Duration LOCK_TIMEOUT = Duration.ofSeconds(55);

    protected final ObjectMapper objectMapper;
    protected final TransactionTemplate transactionTemplate;
    protected final DistributedLockService lock;

    protected AbstractStagedProcessor(ObjectMapper objectMapper,
                                      TransactionTemplate transactionTemplate,
                                      DistributedLockService lock) {
        this.objectMapper = objectMapper;
        this.transactionTemplate = transactionTemplate;
        this.lock = lock;
    }

    protected abstract int getBatchSize();
    protected abstract int getMaxAttempts();
    protected abstract long getRetryDelayMinutes();

    protected abstract String typeName();
    protected abstract String getLockKey();
    protected abstract Class<R> requestType();
    protected abstract List<String> validateRequest(R request, UUID farmId);
    protected abstract List<S> fetchDueRows(int batchSize);
    protected abstract S findForUpdate(UUID stagedId);
    protected abstract void saveStaged(S staged);
    protected abstract PromotionResult promote(S staged, R request);
    protected abstract void setMovedReference(S staged, UUID movedId);

    public record PromotionResult(UUID movedId, String terminalError) {
        public static PromotionResult moved(UUID id) { return new PromotionResult(id, null); }
        public static PromotionResult terminal(String error) { return new PromotionResult(null, error); }
    }

    public void process() {
        lock.runIfLocked(getLockKey(), LOCK_TIMEOUT, () -> {
            List<S> due = fetchDueRows(getBatchSize());
            if (due.isEmpty()) return null;

            log.info("{}Processor: {} row(s) due", typeName(), due.size());
            for (S staged : due) {
                processOne(staged.getId());
            }
            return null;
        });
    }

    private void processOne(UUID stagedId) {
        try {
            transactionTemplate.execute(status -> {
                attemptPromotion(stagedId);
                return null;
            });
        } catch (Exception e) {
            log.error("Staged {} {} promotion failed: {}", typeName(), stagedId, e.getMessage(), e);
            recordFailure(stagedId, e);
        }
    }

    private void attemptPromotion(UUID stagedId) {
        S staged = findForUpdate(stagedId);
        if (staged == null) return;

        LocalDateTime now = LocalDateTime.now();
        if (!isDueForProcessing(staged, now)) return;

        staged.setLastAttemptAt(now);

        R request;
        try {
            request = objectMapper.readValue(staged.getPayloadJson(), requestType());
        } catch (Exception e) {
            onFailure(staged, List.of("Deserialization error: " + e.getMessage()));
            saveStaged(staged);
            return;
        }

        List<String> errors = validateRequest(request, staged.getFarmId());
        if (!errors.isEmpty()) {
            onFailure(staged, errors);
            saveStaged(staged);
            return;
        }

        PromotionResult result = promote(staged, request);
        if (result.terminalError() != null) {
            staged.setValidationErrors(truncate(result.terminalError()));
            markFailed(staged, LocalDateTime.now());
            saveStaged(staged);
            log.warn("Staged {} {} FAILED (terminal): {}", typeName(), staged.getId(), result.terminalError());
            return;
        }

        staged.setValidationErrors(null);
        markMoved(staged, result.movedId(), LocalDateTime.now());
        saveStaged(staged);
        log.info("Staged {} {} MOVED -> {}", typeName(), staged.getId(), result.movedId());
    }

    private void recordFailure(UUID stagedId, Exception cause) {
        try {
            transactionTemplate.execute(status -> {
                S staged = findForUpdate(stagedId);
                if (staged == null) return null;
                onFailure(staged, List.of("Processing error: " + cause.getMessage()));
                saveStaged(staged);
                return null;
            });
        } catch (Exception e) {
            log.error("Failed to record failure state for staged {} {}", typeName(), stagedId, e);
        }
    }

    protected void onFailure(S staged, List<String> errors) {
        int attempt = (staged.getRetryCount() == null ? 0 : staged.getRetryCount()) + 1;
        staged.setRetryCount(attempt);
        staged.setValidationErrors(truncate(String.join("; ", errors)));

        if (attempt >= getMaxAttempts()) {
            markFailed(staged, LocalDateTime.now());
            log.error("Staged {} {} FAILED after {} attempt(s): {}", typeName(), staged.getId(), attempt, errors);
        } else {
            markRetrying(staged, LocalDateTime.now().plusMinutes(getRetryDelayMinutes()));
            log.warn("Staged {} {} RETRY {}/{} scheduled: {}", typeName(), staged.getId(), attempt, getMaxAttempts(), errors);
        }
    }

    protected void markMoved(S staged, UUID movedId, LocalDateTime now) {
        staged.setStatus(StagedStatus.MOVED);
        setMovedReference(staged, movedId);
        staged.setProcessedAt(now);
        staged.setNextRetryAt(null);
    }

    protected void markFailed(S staged, LocalDateTime now) {
        staged.setStatus(StagedStatus.FAILED);
        staged.setProcessedAt(now);
        staged.setNextRetryAt(null);
    }

    protected void markRetrying(S staged, LocalDateTime nextRetry) {
        staged.setStatus(StagedStatus.RETRYING);
        staged.setNextRetryAt(nextRetry);
    }

    protected static boolean isDueForProcessing(StagedSubmission staged, LocalDateTime now) {
        StagedStatus status = staged.getStatus();
        if (status == StagedStatus.PENDING) return true;
        if (status != StagedStatus.RETRYING) return false;
        LocalDateTime nextRetry = staged.getNextRetryAt();
        return nextRetry == null || !nextRetry.isAfter(now);
    }

    protected static String truncate(String s) {
        if (s == null) return null;
        return s.length() <= ERROR_FIELD_LIMIT ? s : s.substring(0, ERROR_FIELD_LIMIT);
    }
}