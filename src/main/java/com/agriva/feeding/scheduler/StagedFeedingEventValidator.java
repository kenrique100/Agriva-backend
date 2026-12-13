package com.agriva.feeding.scheduler;

import com.agriva.feeding.model.dto.request.FeedingRequest;
import com.agriva.feeding.model.dto.request.FeedingSubmissionPayload;
import com.agriva.feeding.model.dto.response.FeedingEventResponse;
import com.agriva.feeding.model.entity.StagedFeedingEvent;
import com.agriva.feeding.port.FeedConsumerPort;
import com.agriva.feeding.repository.StagedFeedingEventRepository;
import com.agriva.feeding.service.FeedConsumptionService;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.UnregisteredConsumerTypeException;
import com.agriva.shared.lock.DistributedLockService;
import com.agriva.shared.models.enums.StagedStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Component
public class StagedFeedingEventValidator
        extends AbstractFeedSubmissionProcessor<StagedFeedingEvent, FeedingSubmissionPayload> {

    private static final String LOCK_KEY = "staged-feeding-event-validator";

    private final StagedFeedingEventRepository stagedRepo;
    private final List<FeedConsumerPort> consumerPorts;
    private final FeedConsumptionService consumptionService;

    @Value("${agriva.feeding.feeding.validator.batch-size:100}")
    private int batchSize;

    @Value("${agriva.feeding.feeding.validator.max-attempts:4}")
    private int maxAttempts;

    @Value("${agriva.feeding.feeding.validator.retry-delay-minutes:1}")
    private long retryDelayMinutes;

    public StagedFeedingEventValidator(ObjectMapper objectMapper,
                                       TransactionTemplate txTemplate,
                                       DistributedLockService lock,
                                       StagedFeedingEventRepository stagedRepo,
                                       List<FeedConsumerPort> consumerPorts,
                                       FeedConsumptionService consumptionService) {
        super(objectMapper, txTemplate, lock);
        this.stagedRepo = stagedRepo;
        this.consumerPorts = consumerPorts;
        this.consumptionService = consumptionService;
    }

    @Scheduled(cron = "${agriva.feeding.feeding.validator.cron:0 * * * * *}")
    public void scheduledProcess() {
        processStaged();
    }

    @Override protected int getBatchSize() { return batchSize; }
    @Override protected int getMaxAttempts() { return maxAttempts; }
    @Override protected long getRetryDelayMinutes() { return retryDelayMinutes; }
    @Override protected String typeName() { return "feeding-event"; }
    @Override protected String getLockKey() { return LOCK_KEY; }
    @Override protected Class<FeedingSubmissionPayload> requestType() {
        return FeedingSubmissionPayload.class;
    }

    @Override protected List<StagedFeedingEvent> fetchDue() {
        return stagedRepo.findDueForProcessing(
                LocalDateTime.now(), StagedStatus.PENDING, StagedStatus.RETRYING,
                PageRequest.of(0, batchSize));
    }

    @Override protected List<StagedFeedingEvent> fetchDueForFarm(UUID farmId) {
        return stagedRepo.findDueForProcessing(
                farmId, LocalDateTime.now(), StagedStatus.PENDING, StagedStatus.RETRYING,
                PageRequest.of(0, batchSize));
    }

    @Override protected List<UUID> farmIdsWithDue() {
        return stagedRepo.findDistinctFarmIdsWithDueRows(
                LocalDateTime.now(), StagedStatus.PENDING, StagedStatus.RETRYING);
    }

    @Override protected StagedFeedingEvent findForUpdate(UUID id) {
        return stagedRepo.findByIdForUpdate(id).orElse(null);
    }

    @Override protected void saveStaged(StagedFeedingEvent staged) {
        stagedRepo.save(staged);
    }

    @Override
    protected List<String> validatePayload(StagedFeedingEvent staged, FeedingSubmissionPayload p) {
        List<String> errors = new ArrayList<>();
        if (p.consumerType() == null) errors.add("consumerType is required");
        if (p.consumerDisplayName() == null || p.consumerDisplayName().isBlank()) {
            errors.add("consumerDisplayName is required");
        }
        if (p.quantityKg() == null || p.quantityKg().signum() <= 0) {
            errors.add("quantityKg must be positive");
        }
        if (p.fedAt() == null) {
            errors.add("fedAt is required");
        } else if (p.fedAt().isAfter(java.time.LocalDate.now())) {
            errors.add("fedAt cannot be in the future");
        }
        return errors;
    }

    @Override
    protected PromotionResult promote(StagedFeedingEvent staged, FeedingSubmissionPayload p) {
        FeedConsumerPort port = consumerPorts.stream()
                .filter(cp -> cp.consumerType() == p.consumerType())
                .findFirst()
                .orElseThrow(() -> new UnregisteredConsumerTypeException(p.consumerType().name()));

        UUID consumerId = port.resolveConsumerIdByDisplayName(staged.getFarmId(), p.consumerDisplayName())
                .orElseThrow(() -> new BusinessException(
                        "Could not resolve consumer '" + p.consumerDisplayName()
                                + "' on this farm"));

        FeedingRequest req = new FeedingRequest();
        req.setConsumerType(p.consumerType());
        req.setConsumerId(consumerId);
        req.setQuantityKg(p.quantityKg());
        req.setFedAt(p.fedAt());
        req.setNotes(p.notes());

        FeedingEventResponse created = consumptionService.feed(
                req, staged.getFarmId(), staged.getSubmittedByUserId());
        return PromotionResult.moved(created.getId());
    }

    @Override
    protected void setMovedReference(StagedFeedingEvent staged, UUID movedId) {
        staged.setMovedFeedingId(movedId);
    }
}