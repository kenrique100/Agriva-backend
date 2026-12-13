package com.agriva.feeding.kafka.submission;

import com.agriva.feeding.model.entity.StagedFeedingIngredient;
import com.agriva.feeding.repository.StagedFeedingIngredientRepository;
import com.agriva.shared.kafka.IdempotencyGuard;
import com.agriva.shared.models.enums.StagedStatus;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class IngredientSubmissionHandler
        extends AbstractFeedSubmissionHandler<StagedFeedingIngredient> {

    private final StagedFeedingIngredientRepository stagedRepo;

    public IngredientSubmissionHandler(StagedFeedingIngredientRepository stagedRepo,
                                       IdempotencyGuard idempotencyGuard) {
        super(idempotencyGuard);
        this.stagedRepo = stagedRepo;
    }

    @Override
    public FeedSubmissionType type() {
        return FeedSubmissionType.INGREDIENT;
    }

    @Override
    protected StagedFeedingIngredient buildStaged(FeedSubmissionEvent event) {
        return StagedFeedingIngredient.builder()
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
    protected void persist(StagedFeedingIngredient staged) {
        stagedRepo.save(staged);
    }

    @Override
    protected String typeLabel() {
        return "ingredient";
    }
}