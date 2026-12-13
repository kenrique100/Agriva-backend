package com.agriva.feeding.kafka.submission;

import com.agriva.shared.kafka.IdempotencyGuard;
import com.agriva.shared.models.entity.StagedSubmission;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
public abstract class AbstractFeedSubmissionHandler<S extends StagedSubmission>
        implements FeedSubmissionHandler {

    protected final IdempotencyGuard idempotencyGuard;

    protected AbstractFeedSubmissionHandler(IdempotencyGuard idempotencyGuard) {
        this.idempotencyGuard = idempotencyGuard;
    }

    protected abstract S buildStaged(FeedSubmissionEvent event);

    protected abstract void persist(S staged);

    protected abstract String typeLabel();

    @Override
    @Transactional
    public void handle(FeedSubmissionEvent event) {
        if (event.payloadJson() == null) {
            log.warn("Skipping {} submission {} with null payload",
                    typeLabel(), event.submissionId());
            return;
        }
        if (!idempotencyGuard.tryMarkProcessed(
                event.submissionId(), FeedSubmissionKafkaConfig.STAGING_CONSUMER_GROUP)) {
            log.info("Duplicate {} submission {} — skipping",
                    typeLabel(), event.submissionId());
            return;
        }
        S staged = buildStaged(event);
        persist(staged);
        log.info("Staged {} submission {} persisted", typeLabel(), staged.getId());
    }
}