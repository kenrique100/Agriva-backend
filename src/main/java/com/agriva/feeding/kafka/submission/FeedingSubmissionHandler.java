package com.agriva.feeding.kafka.submission;

import com.agriva.feeding.model.entity.StagedFeedingEvent;
import com.agriva.feeding.repository.StagedFeedingEventRepository;
import com.agriva.shared.kafka.IdempotencyGuard;
import com.agriva.shared.models.enums.StagedStatus;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class FeedingSubmissionHandler
        extends AbstractFeedSubmissionHandler<StagedFeedingEvent> {

    private final StagedFeedingEventRepository stagedRepo;

    public FeedingSubmissionHandler(StagedFeedingEventRepository stagedRepo,
                                    IdempotencyGuard idempotencyGuard) {
        super(idempotencyGuard);
        this.stagedRepo = stagedRepo;
    }

    @Override
    public FeedSubmissionType type() {
        return FeedSubmissionType.FEEDING;
    }

    @Override
    protected StagedFeedingEvent buildStaged(FeedSubmissionEvent event) {
        return StagedFeedingEvent.builder()
                .id(event.submissionId())
                .farmId(event.farmId())
                .payloadJson(event.payloadJson())
                .status(StagedStatus.PENDING)
                .submittedByUserId(event.submittedByUserId())
                .submittedByEmail(event.submittedByEmail())
                .submittedAt(event.submittedAt() != null
                        ? event.submittedAt() : LocalDateTime.now())
                .batchId(event.batchId())
                .rowNumber(event.rowNumber())
                .retryCount(0)
                .build();
    }

    @Override
    protected void persist(StagedFeedingEvent staged) {
        stagedRepo.save(staged);
    }

    @Override
    protected String typeLabel() {
        return "feeding";
    }
}