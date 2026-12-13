package com.agriva.feeding.scheduler;

import com.agriva.feeding.model.dto.request.ProductionRequest;
import com.agriva.feeding.model.dto.request.ProductionSubmissionPayload;
import com.agriva.feeding.model.dto.response.FeedBatchResponse;
import com.agriva.feeding.model.entity.StagedFeedingProduction;
import com.agriva.feeding.repository.FormulationRepository;
import com.agriva.feeding.repository.StagedFeedingProductionRepository;
import com.agriva.feeding.service.ProductionService;
import com.agriva.shared.exception.ResourceNotFoundException;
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
public class StagedFeedingProductionValidator
        extends AbstractFeedSubmissionProcessor<StagedFeedingProduction, ProductionSubmissionPayload> {

    private static final String LOCK_KEY = "staged-feeding-production-validator";

    private final StagedFeedingProductionRepository stagedRepo;
    private final FormulationRepository formulationRepo;
    private final ProductionService productionService;

    @Value("${agriva.feeding.production.validator.batch-size:100}")
    private int batchSize;

    @Value("${agriva.feeding.production.validator.max-attempts:4}")
    private int maxAttempts;

    @Value("${agriva.feeding.production.validator.retry-delay-minutes:1}")
    private long retryDelayMinutes;

    public StagedFeedingProductionValidator(ObjectMapper objectMapper,
                                            TransactionTemplate txTemplate,
                                            DistributedLockService lock,
                                            StagedFeedingProductionRepository stagedRepo,
                                            FormulationRepository formulationRepo,
                                            ProductionService productionService) {
        super(objectMapper, txTemplate, lock);
        this.stagedRepo = stagedRepo;
        this.formulationRepo = formulationRepo;
        this.productionService = productionService;
    }

    @Scheduled(cron = "${agriva.feeding.production.validator.cron:0 * * * * *}")
    public void scheduledProcess() {
        processStaged();
    }

    @Override protected int getBatchSize() { return batchSize; }
    @Override protected int getMaxAttempts() { return maxAttempts; }
    @Override protected long getRetryDelayMinutes() { return retryDelayMinutes; }
    @Override protected String typeName() { return "feeding-production"; }
    @Override protected String getLockKey() { return LOCK_KEY; }
    @Override protected Class<ProductionSubmissionPayload> requestType() {
        return ProductionSubmissionPayload.class;
    }

    @Override protected List<StagedFeedingProduction> fetchDue() {
        return stagedRepo.findDueForProcessing(
                LocalDateTime.now(), StagedStatus.PENDING, StagedStatus.RETRYING,
                PageRequest.of(0, batchSize));
    }

    @Override protected List<StagedFeedingProduction> fetchDueForFarm(UUID farmId) {
        return stagedRepo.findDueForProcessing(
                farmId, LocalDateTime.now(), StagedStatus.PENDING, StagedStatus.RETRYING,
                PageRequest.of(0, batchSize));
    }

    @Override protected List<UUID> farmIdsWithDue() {
        return stagedRepo.findDistinctFarmIdsWithDueRows(
                LocalDateTime.now(), StagedStatus.PENDING, StagedStatus.RETRYING);
    }

    @Override protected StagedFeedingProduction findForUpdate(UUID id) {
        return stagedRepo.findByIdForUpdate(id).orElse(null);
    }

    @Override protected void saveStaged(StagedFeedingProduction staged) {
        stagedRepo.save(staged);
    }

    @Override
    protected List<String> validatePayload(StagedFeedingProduction staged, ProductionSubmissionPayload p) {
        List<String> errors = new ArrayList<>();
        if (p.formulationName() == null || p.formulationName().isBlank()) {
            errors.add("formulationName is required");
        }
        if (p.producedKg() == null || p.producedKg().signum() <= 0) {
            errors.add("producedKg must be positive");
        }
        if (p.productionDate() == null) {
            errors.add("productionDate is required");
        } else if (p.productionDate().isAfter(java.time.LocalDate.now())) {
            errors.add("productionDate cannot be in the future");
        }
        return errors;
    }

    @Override
    protected PromotionResult promote(StagedFeedingProduction staged, ProductionSubmissionPayload p) {
        var formulation = formulationRepo.findMostRecentByFarmIdAndNameLive(
                        staged.getFarmId(), p.formulationName())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Formulation not found: " + p.formulationName()));

        ProductionRequest req = new ProductionRequest();
        req.setFormulationId(formulation.getId());
        req.setProducedKg(p.producedKg());
        req.setProductionDate(p.productionDate());
        req.setNotes(p.notes());
        req.setForecastId(p.forecastId());

        FeedBatchResponse created = productionService.produce(
                req, staged.getFarmId(), staged.getSubmittedByUserId());
        return PromotionResult.moved(created.getId());
    }

    @Override
    protected void setMovedReference(StagedFeedingProduction staged, UUID movedId) {
        staged.setMovedBatchId(movedId);
    }
}