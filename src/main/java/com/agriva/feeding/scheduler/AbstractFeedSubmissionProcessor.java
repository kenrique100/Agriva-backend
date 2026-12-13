package com.agriva.feeding.scheduler;

import com.agriva.shared.lock.DistributedLockService;
import com.agriva.shared.models.entity.StagedSubmission;
import com.agriva.shared.models.enums.StagedStatus;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
public abstract class AbstractFeedSubmissionProcessor<S extends StagedSubmission, R> {

    protected static final int ERROR_FIELD_LIMIT = 1990;
    protected static final Duration LOCK_TIMEOUT = Duration.ofSeconds(55);

    protected final ObjectMapper objectMapper;
    protected final TransactionTemplate txTemplate;
    protected final DistributedLockService lock;

    @Value("${agriva.feeding.validator.per-farm-lock.enabled:false}")
    protected boolean perFarmLockEnabled;

    protected AbstractFeedSubmissionProcessor(ObjectMapper objectMapper,
                                              TransactionTemplate txTemplate,
                                              DistributedLockService lock) {
        this.objectMapper = objectMapper;
        this.txTemplate = txTemplate;
        this.lock = lock;
    }

    // ---- Subclass configuration ----
    protected abstract int getBatchSize();
    protected abstract int getMaxAttempts();
    protected abstract long getRetryDelayMinutes();
    protected abstract String typeName();
    protected abstract String getLockKey();
    protected abstract Class<R> requestType();

    // ---- Subclass data access ----
    protected abstract List<S> fetchDue();
    protected abstract List<S> fetchDueForFarm(UUID farmId);
    protected abstract List<UUID> farmIdsWithDue();
    protected abstract S findForUpdate(UUID id);
    protected abstract void saveStaged(S staged);

    // ---- Subclass business ----
    protected abstract List<String> validatePayload(S staged, R request);
    protected abstract PromotionResult promote(S staged, R request);
    protected abstract void setMovedReference(S staged, UUID movedId);

    public record PromotionResult(UUID movedId, String terminalError) {
        public static PromotionResult moved(UUID id) { return new PromotionResult(id, null); }
        public static PromotionResult terminal(String error) { return new PromotionResult(null, error); }
    }

    public void processStaged() {
        if (perFarmLockEnabled) {
            processStagedPerFarm();
        } else {
            processStagedGlobal();
        }
    }

    public void processOneImmediately(UUID id) {
        processRow(id);
    }


    private void processStagedGlobal() {
        lock.runIfLocked(getLockKey(), LOCK_TIMEOUT, () -> {
            runBatch(fetchDue());
            return null;
        });
    }

    private void processStagedPerFarm() {
        for (UUID farmId : farmIdsWithDue()) {
            String farmLockKey = getLockKey() + ":" + farmId;
            lock.runIfLocked(farmLockKey, LOCK_TIMEOUT, () -> {
                runBatch(fetchDueForFarm(farmId));
                return null;
            });
        }
    }

    private void runBatch(List<S> due) {
        if (due.isEmpty()) return;
        log.info("{}Processor: {} row(s) due", typeName(), due.size());
        for (S staged : due) {
            processRow(staged.getId());
        }
    }

    private void processRow(UUID id) {
        try {
            txTemplate.execute(status -> { tryProcessOne(id); return null; });
        } catch (Exception ex) {
            log.warn("Staged {} {} failed (transient): {}", typeName(), id, ex.getMessage());
            try {
                txTemplate.execute(status -> { recordFailure(id, ex.getMessage()); return null; });
            } catch (Exception recordEx) {
                log.error("Failed to record failure for {}: {}", id, recordEx.getMessage(), recordEx);
            }
        }
    }

    private void tryProcessOne(UUID id) {
        S staged = findForUpdate(id);
        if (staged == null || !isDue(staged, LocalDateTime.now())) return;

        staged.setLastAttemptAt(LocalDateTime.now());

        R request;
        try {
            request = objectMapper.readValue(staged.getPayloadJson(), requestType());
        } catch (JsonProcessingException e) {
            markTerminal(staged, "Invalid JSON payload: " + e.getMessage());
            return;
        } catch (Exception e) {
            markTerminal(staged, "Invalid payload: " + e.getMessage());
            return;
        }

        List<String> errors = validatePayload(staged, request);
        if (!errors.isEmpty()) {
            markTerminal(staged, String.join("; ", errors));
            return;
        }

        PromotionResult result;
        try {
            result = promote(staged, request);
        } catch (IllegalArgumentException | com.agriva.shared.exception.BusinessException
                 | com.agriva.shared.exception.ResourceNotFoundException
                 | com.agriva.shared.exception.ConsumerNotFoundInDomainException
                 | com.agriva.shared.exception.UnregisteredConsumerTypeException e) {
            markTerminal(staged, e.getMessage());
            return;
        }

        if (result.terminalError() != null) {
            markTerminal(staged, result.terminalError());
            return;
        }

        staged.setValidationErrors(null);
        markMoved(staged, result.movedId(), LocalDateTime.now());
    }

    protected void markTerminal(S staged, String msg) {
        int current = staged.getRetryCount() == null ? 0 : staged.getRetryCount();
        int next = Math.min(current + 1, getMaxAttempts());
        staged.setRetryCount(next);
        staged.setValidationErrors(truncate(msg));
        staged.setStatus(StagedStatus.FAILED);
        staged.setProcessedAt(LocalDateTime.now());
        staged.setNextRetryAt(null);
        saveStaged(staged);
        log.warn("Staged {} {} FAILED (terminal): {}", typeName(), staged.getId(), msg);
    }

    protected void markMoved(S staged, UUID movedId, LocalDateTime now) {
        staged.setStatus(StagedStatus.MOVED);
        setMovedReference(staged, movedId);
        staged.setProcessedAt(now);
        staged.setNextRetryAt(null);
        saveStaged(staged);
        log.info("Staged {} {} MOVED -> {}", typeName(), staged.getId(), movedId);
    }

    private void recordFailure(UUID id, String message) {
        S staged = findForUpdate(id);
        if (staged == null) return;

        staged.setLastAttemptAt(LocalDateTime.now());
        int current = staged.getRetryCount() == null ? 0 : staged.getRetryCount();
        int attempt = Math.min(current + 1, getMaxAttempts());
        staged.setRetryCount(attempt);
        staged.setValidationErrors(truncate(message));

        if (attempt >= getMaxAttempts()) {
            staged.setStatus(StagedStatus.FAILED);
            staged.setProcessedAt(LocalDateTime.now());
            staged.setNextRetryAt(null);
            log.error("Staged {} {} FAILED after {} attempts: {}",
                    typeName(), staged.getId(), attempt, message);
        } else {
            staged.setStatus(StagedStatus.RETRYING);
            staged.setNextRetryAt(LocalDateTime.now().plusMinutes(getRetryDelayMinutes()));
            log.warn("Staged {} {} RETRY {}/{} — {}",
                    typeName(), staged.getId(), attempt, getMaxAttempts(), message);
        }
        saveStaged(staged);
    }

    protected static String truncate(String s) {
        if (s == null) return null;
        return s.length() <= ERROR_FIELD_LIMIT ? s : s.substring(0, ERROR_FIELD_LIMIT);
    }

    protected static boolean isDue(StagedSubmission s, LocalDateTime now) {
        if (s.getStatus() == StagedStatus.PENDING) return true;
        if (s.getStatus() != StagedStatus.RETRYING) return false;
        return s.getNextRetryAt() == null || !s.getNextRetryAt().isAfter(now);
    }
}