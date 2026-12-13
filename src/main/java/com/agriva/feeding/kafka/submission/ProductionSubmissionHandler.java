package com.agriva.feeding.kafka.submission;

import com.agriva.feeding.model.entity.StagedFeedingProduction;
import com.agriva.feeding.repository.StagedFeedingProductionRepository;
import com.agriva.shared.kafka.IdempotencyGuard;
import com.agriva.shared.models.enums.StagedStatus;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class ProductionSubmissionHandler
        extends AbstractFeedSubmissionHandler<StagedFeedingProduction> {

    private final StagedFeedingProductionRepository stagedRepo;

    public ProductionSubmissionHandler(StagedFeedingProductionRepository stagedRepo,
                                       IdempotencyGuard idempotencyGuard) {
        super(idempotencyGuard);
        this.stagedRepo = stagedRepo;
    }

    @Override
    public FeedSubmissionType type() {
        return FeedSubmissionType.PRODUCTION;
    }

    @Override
    protected StagedFeedingProduction buildStaged(FeedSubmissionEvent event) {
        return StagedFeedingProduction.builder()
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
    protected void persist(StagedFeedingProduction staged) {
        stagedRepo.save(staged);
    }

    @Override
    protected String typeLabel() {
        return "production";
    }
}