package com.agriva.feeding.scheduler;

import com.agriva.feeding.model.dto.request.IngredientRequest;
import com.agriva.feeding.model.dto.request.IngredientSubmissionPayload;
import com.agriva.feeding.model.dto.response.IngredientResponse;
import com.agriva.feeding.model.entity.StagedFeedingIngredient;
import com.agriva.feeding.repository.StagedFeedingIngredientRepository;
import com.agriva.feeding.service.IngredientService;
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
public class StagedFeedingIngredientValidator
        extends AbstractFeedSubmissionProcessor<StagedFeedingIngredient, IngredientSubmissionPayload> {

    private static final String LOCK_KEY = "staged-feeding-ingredient-validator";

    private final StagedFeedingIngredientRepository stagedRepo;
    private final IngredientService ingredientService;

    @Value("${agriva.feeding.ingredient.validator.batch-size:100}")
    private int batchSize;

    @Value("${agriva.feeding.ingredient.validator.max-attempts:4}")
    private int maxAttempts;

    @Value("${agriva.feeding.ingredient.validator.retry-delay-minutes:1}")
    private long retryDelayMinutes;

    public StagedFeedingIngredientValidator(ObjectMapper objectMapper,
                                            TransactionTemplate txTemplate,
                                            DistributedLockService lock,
                                            StagedFeedingIngredientRepository stagedRepo,
                                            IngredientService ingredientService) {
        super(objectMapper, txTemplate, lock);
        this.stagedRepo = stagedRepo;
        this.ingredientService = ingredientService;
    }

    @Scheduled(cron = "${agriva.feeding.ingredient.validator.cron:0 * * * * *}")
    public void scheduledProcess() {
        processStaged();
    }

    @Override protected int getBatchSize() { return batchSize; }
    @Override protected int getMaxAttempts() { return maxAttempts; }
    @Override protected long getRetryDelayMinutes() { return retryDelayMinutes; }
    @Override protected String typeName() { return "feeding-ingredient"; }
    @Override protected String getLockKey() { return LOCK_KEY; }
    @Override protected Class<IngredientSubmissionPayload> requestType() {
        return IngredientSubmissionPayload.class;
    }

    @Override protected List<StagedFeedingIngredient> fetchDue() {
        return stagedRepo.findDueForProcessing(
                LocalDateTime.now(), StagedStatus.PENDING, StagedStatus.RETRYING,
                PageRequest.of(0, batchSize));
    }

    @Override protected List<StagedFeedingIngredient> fetchDueForFarm(UUID farmId) {
        return stagedRepo.findDueForProcessing(
                farmId, LocalDateTime.now(), StagedStatus.PENDING, StagedStatus.RETRYING,
                PageRequest.of(0, batchSize));
    }

    @Override protected List<UUID> farmIdsWithDue() {
        return stagedRepo.findDistinctFarmIdsWithDueRows(
                LocalDateTime.now(), StagedStatus.PENDING, StagedStatus.RETRYING);
    }

    @Override protected StagedFeedingIngredient findForUpdate(UUID id) {
        return stagedRepo.findByIdForUpdate(id).orElse(null);
    }

    @Override protected void saveStaged(StagedFeedingIngredient staged) {
        stagedRepo.save(staged);
    }

    @Override
    protected List<String> validatePayload(StagedFeedingIngredient staged, IngredientSubmissionPayload p) {
        List<String> errors = new ArrayList<>();
        if (p.name() == null || p.name().isBlank()) errors.add("name is required");
        if (p.unit() == null) errors.add("unit is required");
        if (p.quantity() != null && p.quantity().signum() < 0) errors.add("quantity cannot be negative");
        return errors;
    }

    @Override
    protected PromotionResult promote(StagedFeedingIngredient staged, IngredientSubmissionPayload p) {
        IngredientRequest req = new IngredientRequest();
        req.setName(p.name());
        req.setUnit(p.unit());
        req.setCostPerUnit(p.costPerUnit());
        req.setCurrency(p.currency());
        req.setSupplier(p.supplier());
        req.setDensityKgPerL(p.densityKgPerL());
        req.setCrudeProteinPct(p.crudeProteinPct());

        IngredientResponse created = ingredientService.createWithInitialStock(
                req, p.quantity(), staged.getFarmId(), staged.getSubmittedByUserId());
        return PromotionResult.moved(created.getId());
    }

    @Override
    protected void setMovedReference(StagedFeedingIngredient staged, UUID movedId) {
        staged.setMovedIngredientId(movedId);
    }
}