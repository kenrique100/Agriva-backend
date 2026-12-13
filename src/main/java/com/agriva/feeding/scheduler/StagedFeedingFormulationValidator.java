package com.agriva.feeding.scheduler;

import com.agriva.feeding.model.dto.request.FormulationRequest;
import com.agriva.feeding.model.dto.request.FormulationSubmissionPayload;
import com.agriva.feeding.model.dto.response.FormulationResponse;
import com.agriva.feeding.model.entity.StagedFeedingFormulation;
import com.agriva.feeding.repository.IngredientRepository;
import com.agriva.feeding.repository.StagedFeedingFormulationRepository;
import com.agriva.feeding.service.FormulationService;
import com.agriva.shared.exception.BusinessException;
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
public class StagedFeedingFormulationValidator
        extends AbstractFeedSubmissionProcessor<StagedFeedingFormulation, FormulationSubmissionPayload> {

    private static final String LOCK_KEY = "staged-feeding-formulation-validator";

    private final StagedFeedingFormulationRepository stagedRepo;
    private final IngredientRepository ingredientRepo;
    private final FormulationService formulationService;

    @Value("${agriva.feeding.formulation.validator.batch-size:100}")
    private int batchSize;

    @Value("${agriva.feeding.formulation.validator.max-attempts:4}")
    private int maxAttempts;

    @Value("${agriva.feeding.formulation.validator.retry-delay-minutes:1}")
    private long retryDelayMinutes;

    public StagedFeedingFormulationValidator(ObjectMapper objectMapper,
                                             TransactionTemplate txTemplate,
                                             DistributedLockService lock,
                                             StagedFeedingFormulationRepository stagedRepo,
                                             IngredientRepository ingredientRepo,
                                             FormulationService formulationService) {
        super(objectMapper, txTemplate, lock);
        this.stagedRepo = stagedRepo;
        this.ingredientRepo = ingredientRepo;
        this.formulationService = formulationService;
    }

    @Scheduled(cron = "${agriva.feeding.formulation.validator.cron:0 * * * * *}")
    public void scheduledProcess() {
        processStaged();
    }

    @Override protected int getBatchSize() { return batchSize; }
    @Override protected int getMaxAttempts() { return maxAttempts; }
    @Override protected long getRetryDelayMinutes() { return retryDelayMinutes; }
    @Override protected String typeName() { return "feeding-formulation"; }
    @Override protected String getLockKey() { return LOCK_KEY; }
    @Override protected Class<FormulationSubmissionPayload> requestType() {
        return FormulationSubmissionPayload.class;
    }

    @Override protected List<StagedFeedingFormulation> fetchDue() {
        return stagedRepo.findDueForProcessing(
                LocalDateTime.now(), StagedStatus.PENDING, StagedStatus.RETRYING,
                PageRequest.of(0, batchSize));
    }

    @Override protected List<StagedFeedingFormulation> fetchDueForFarm(UUID farmId) {
        return stagedRepo.findDueForProcessing(
                farmId, LocalDateTime.now(), StagedStatus.PENDING, StagedStatus.RETRYING,
                PageRequest.of(0, batchSize));
    }

    @Override protected List<UUID> farmIdsWithDue() {
        return stagedRepo.findDistinctFarmIdsWithDueRows(
                LocalDateTime.now(), StagedStatus.PENDING, StagedStatus.RETRYING);
    }

    @Override protected StagedFeedingFormulation findForUpdate(UUID id) {
        return stagedRepo.findByIdForUpdate(id).orElse(null);
    }

    @Override protected void saveStaged(StagedFeedingFormulation staged) {
        stagedRepo.save(staged);
    }

    @Override
    protected List<String> validatePayload(StagedFeedingFormulation staged, FormulationSubmissionPayload p) {
        List<String> errors = new ArrayList<>();
        if (p.name() == null || p.name().isBlank()) errors.add("name is required");
        if (p.targetSpecies() == null || p.targetSpecies().isBlank()) errors.add("targetSpecies is required");
        if (p.mode() == null) errors.add("mode is required");
        if (p.targetQuantityKg() == null || p.targetQuantityKg().signum() <= 0) {
            errors.add("targetQuantityKg must be positive");
        }
        return errors;
    }

    @Override
    protected PromotionResult promote(StagedFeedingFormulation staged, FormulationSubmissionPayload p) {
        FormulationRequest req = new FormulationRequest();
        req.setName(p.name());
        req.setTargetSpecies(p.targetSpecies());
        req.setMode(p.mode());
        req.setTargetQuantityKg(p.targetQuantityKg());
        req.setTargetCpValue(p.targetCpValue());

        if (p.lines() != null && !p.lines().isEmpty()) {
            UUID farmId = staged.getFarmId();
            List<FormulationRequest.Line> lines = p.lines().stream().map(l -> {
                var ingredient = ingredientRepo.findByFarmIdAndNameLive(farmId, l.ingredientName())
                        .orElseThrow(() -> new BusinessException(
                                "Ingredient not found on farm: " + l.ingredientName()));
                if (l.quantityKg() == null || l.quantityKg().signum() <= 0) {
                    throw new BusinessException(
                            "quantityKg must be > 0 for ingredient " + l.ingredientName());
                }
                FormulationRequest.Line fLine = new FormulationRequest.Line();
                fLine.setIngredientId(ingredient.getId());
                fLine.setQuantityKg(l.quantityKg());
                return fLine;
            }).toList();
            req.setLines(lines);
        }

        FormulationResponse created = formulationService.createFormulation(
                req, staged.getFarmId(), staged.getSubmittedByUserId());
        return PromotionResult.moved(created.getId());
    }

    @Override
    protected void setMovedReference(StagedFeedingFormulation staged, UUID movedId) {
        staged.setMovedFormulationId(movedId);
    }
}