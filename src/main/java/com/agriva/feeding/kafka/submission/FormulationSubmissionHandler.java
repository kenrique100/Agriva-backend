package com.agriva.feeding.kafka.submission;

import com.agriva.feeding.model.entity.StagedFeedingFormulation;
import com.agriva.feeding.repository.StagedFeedingFormulationRepository;
import com.agriva.shared.kafka.IdempotencyGuard;
import com.agriva.shared.models.enums.StagedStatus;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class FormulationSubmissionHandler
        extends AbstractFeedSubmissionHandler<StagedFeedingFormulation> {

    private final StagedFeedingFormulationRepository stagedRepo;

    public FormulationSubmissionHandler(StagedFeedingFormulationRepository stagedRepo,
                                        IdempotencyGuard idempotencyGuard) {
        super(idempotencyGuard);
        this.stagedRepo = stagedRepo;
    }

    @Override
    public FeedSubmissionType type() {
        return FeedSubmissionType.FORMULATION;
    }

    @Override
    protected StagedFeedingFormulation buildStaged(FeedSubmissionEvent event) {
        return StagedFeedingFormulation.builder()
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
    protected void persist(StagedFeedingFormulation staged) {
        stagedRepo.save(staged);
    }

    @Override
    protected String typeLabel() {
        return "formulation";
    }
}