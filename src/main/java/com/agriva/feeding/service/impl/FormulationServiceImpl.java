package com.agriva.feeding.service.impl;

import com.agriva.feeding.calculator.*;
import com.agriva.feeding.mapper.FormulationMapper;
import com.agriva.feeding.model.dto.request.FormulationRequest;
import com.agriva.feeding.model.dto.response.FormulationResponse;
import com.agriva.feeding.model.entity.Formulation;
import com.agriva.feeding.model.entity.FormulationLine;
import com.agriva.feeding.model.entity.Ingredient;
import com.agriva.feeding.model.entity.IngredientStock;
import com.agriva.feeding.repository.DemandForecastRepository;
import com.agriva.feeding.repository.FormulationLineRepository;
import com.agriva.feeding.repository.FormulationRepository;
import com.agriva.feeding.repository.FormulationTemplateRepository;
import com.agriva.feeding.repository.IngredientRepository;
import com.agriva.feeding.repository.IngredientStockRepository;
import com.agriva.feeding.service.FormulationService;
import com.agriva.feeding.utils.FeedJsonSerializer;
import com.agriva.feeding.utils.IngredientCrudeProteinResolver;
import com.agriva.feeding.utils.OptimizationInputAssembler;
import com.agriva.shared.currency.CurrencyConversionService;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.ResourceNotFoundException;
import com.agriva.shared.models.enums.Currency;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class FormulationServiceImpl implements FormulationService {

    private final FeedFormulationCalculator calculator;
    private final FormulationCpCalculator cpCalculator;
    private final FormulationRepository formulationRepository;
    private final FormulationLineRepository lineRepository;
    private final IngredientRepository ingredientRepository;
    private final IngredientStockRepository stockRepository;
    private final FormulationTemplateRepository templateRepository;
    private final DemandForecastRepository demandForecastRepository;
    private final FormulationMapper mapper;
    private final FeedJsonSerializer jsonSerializer;
    private final IngredientCrudeProteinResolver cpResolver;
    private final OptimizationInputAssembler optimizationInputAssembler;
    private final CurrencyConversionService currencyConversionService;

    private Currency resolveDisplayCurrency(UUID userId, Currency displayCurrency) {
        if (displayCurrency != null) return displayCurrency;
        if (userId != null) return currencyConversionService.getPreferredCurrency(userId);
        return Currency.XAF;
    }

    @Override
    @Transactional
    public FormulationResponse createFormulation(FormulationRequest request,
                                                 UUID farmId, UUID userId) {
        Computed computed = computeAndPersist(request, farmId, userId);

        BigDecimal computedCp = computeBlendCp(computed.lines());
        if (computedCp != null) {
            Formulation formulation = computed.formulation();
            formulation.setComputedCpValue(computedCp);
            formulationRepository.save(formulation);
        }

        Currency target = resolveDisplayCurrency(userId, null);
        return mapper.toResponse(computed.formulation(), computed.lines(), target);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<FormulationResponse> listFormulations(UUID farmId, Pageable pageable, Currency displayCurrency) {
        Page<Formulation> page = formulationRepository.findByFarmIdLive(farmId, pageable);
        Currency target = displayCurrency != null ? displayCurrency : Currency.XAF;
        if (page.isEmpty()) return page.map(f -> mapper.toResponse(f, List.of(), target));

        List<UUID> ids = page.getContent().stream().map(Formulation::getId).toList();
        Map<UUID, List<FormulationLine>> linesByFormulation =
                lineRepository.findByFormulationIdInOrderByFormulationIdAscPercentageDesc(ids)
                        .stream()
                        .collect(Collectors.groupingBy(FormulationLine::getFormulationId));

        return page.map(f -> mapper.toResponse(
                f, linesByFormulation.getOrDefault(f.getId(), List.of()), target));
    }

    @Override
    @Transactional(readOnly = true)
    public FormulationResponse getFormulation(UUID id, UUID farmId, Currency displayCurrency) {
        Formulation f = formulationRepository.findByIdAndFarmIdLive(id, farmId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Formulation not found with ID: " + id));
        Currency target = displayCurrency != null ? displayCurrency : Currency.XAF;
        return mapper.toResponse(f,
                lineRepository.findByFormulationIdOrderByPercentageDesc(id), target);
    }

    @Override
    @Transactional
    public void deleteFormulation(UUID id, UUID farmId, UUID userId) {
        Formulation f = formulationRepository.findByIdAndFarmIdLive(id, farmId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Formulation not found with ID: " + id));

        f.setDeletedAt(LocalDateTime.now());
        formulationRepository.save(f);

        log.info("Formulation {} soft-deleted from farm {} (by={})", id, farmId, userId);
    }

    private Computed computeAndPersist(FormulationRequest request, UUID farmId, UUID userId) {
        if (formulationRepository.findMostRecentByFarmIdAndNameLive(farmId, request.getName()).isPresent()) {
            throw new BusinessException(
                    "A formulation with the name '" + request.getName()
                            + "' already exists on this farm");
        }

        if (request.getMode() == FormulationMode.ALGORITHM
                && (request.getTargetQuantityKg() == null
                || request.getTargetQuantityKg().compareTo(BigDecimal.ZERO) <= 0)) {
            throw new BusinessException("targetQuantityKg is required for ALGORITHM mode");
        }
        if (request.getMode() == FormulationMode.CUSTOM
                && (request.getLines() == null || request.getLines().isEmpty())) {
            throw new BusinessException("lines[] is required for CUSTOM mode");
        }
        if (request.getMode() == FormulationMode.ALGORITHM
                && request.getLines() != null && !request.getLines().isEmpty()) {
            throw new BusinessException(
                    "ALGORITHM mode derives ingredients from the template or optimizer "
                            + "and does not accept explicit ingredient lines.");
        }
        if (request.getMode() == FormulationMode.CUSTOM) {
            for (var line : request.getLines()) {
                if (line.getQuantityKg() == null || line.getQuantityKg().signum() <= 0) {
                    throw new BusinessException(
                            "Line quantityKg must be > 0 for ingredient "
                                    + line.getIngredientId());
                }
            }
        }
        if (!calculator.supportedModes().contains(request.getMode())) {
            throw new UnsupportedOperationException(
                    "Calculator does not support mode " + request.getMode());
        }
        if (request.getFormulaTemplateId() != null) {
            templateRepository.findByIdOrSystemForFarm(request.getFormulaTemplateId(), farmId)
                    .orElseThrow(() -> new BusinessException(
                            "Formulation template not found or not accessible"));
        }
        if (request.getForecastId() != null) {
            demandForecastRepository.findByIdAndFarmIdLive(request.getForecastId(), farmId)
                    .orElseThrow(() -> new BusinessException(
                            "Forecast not found or not accessible on this farm: "
                                    + request.getForecastId()));
        }

        List<Ingredient> ingredients = ingredientRepository.findAllByFarmIdLive(farmId);
        Map<UUID, IngredientStock> stockById = stockRepository.findAllByFarmId(farmId).stream()
                .collect(Collectors.toMap(IngredientStock::getIngredientId, s -> s));
        Map<UUID, String> nameById = ingredients.stream()
                .collect(Collectors.toMap(Ingredient::getId, Ingredient::getName));
        Map<UUID, BigDecimal> cpById = cpResolver.resolveByIngredientId(farmId);

        List<AvailableIngredient> available = ingredients.stream()
                .map(i -> {
                    IngredientStock s = stockById.get(i.getId());
                    BigDecimal qty = s == null ? BigDecimal.ZERO : s.getQuantityOnHand();
                    return new AvailableIngredient(
                            i.getId(), i.getName(), qty, i.getUnit().name(),
                            i.getCostPerUnit(), cpById.get(i.getId()), i.getDensityKgPerL());
                })
                .toList();

        List<ManualLine> manualLines = request.getMode() == FormulationMode.CUSTOM
                ? request.getLines().stream()
                  .map(l -> new ManualLine(l.getIngredientId(), l.getQuantityKg()))
                  .toList()
                : List.of();

        OptimizationInput optimizationInput = null;
        if (request.getMode() == FormulationMode.ALGORITHM
                && request.getFormulaTemplateId() == null) {
            optimizationInput = optimizationInputAssembler.assemble(
                    request, ingredients, stockById, farmId);
            if (optimizationInput == null) {
                throw new BusinessException(
                        "ALGORITHM mode requires either a formulaTemplateId or resolvable "
                                + "nutrient targets for the given consumerType/species/stage. "
                                + "No species requirement profile found for consumerType="
                                + request.getConsumerType() + ", species="
                                + request.getTargetSpecies() + ", productionType="
                                + request.getProductionType() + ", growthStage="
                                + request.getGrowthStage());
            }
        }

        FormulationInput input = new FormulationInput(
                farmId, request.getMode(), request.getTargetSpecies(),
                request.getTargetQuantityKg(), request.getTargetCpValue(),
                available, manualLines, request.getFormulaTemplateId(),
                optimizationInput);

        FormulationResult result = calculator.calculate(input);

        for (FormulationLineResult line : result.lines()) {
            AvailableIngredient ai = available.stream()
                    .filter(a -> a.ingredientId().equals(line.ingredientId()))
                    .findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Calculator returned an unknown ingredientId: " + line.ingredientId()));
            if (ai.quantityOnHand().compareTo(line.quantityInStockUnit()) < 0) {
                throw new com.agriva.shared.exception.InsufficientIngredientQuantityException(
                        ai.name(), line.quantityInStockUnit(), ai.quantityOnHand(), ai.unit());
            }
        }

        BigDecimal effectiveTargetKg = request.getTargetQuantityKg() != null
                ? request.getTargetQuantityKg()
                : result.totalKg();

        Formulation formulation = Formulation.builder()
                .farmId(farmId)
                .name(request.getName().trim())
                .targetSpecies(request.getTargetSpecies())
                .mode(request.getMode())
                .targetQuantityKg(effectiveTargetKg)
                .targetCpValue(request.getTargetCpValue())
                .formulaTemplateId(request.getFormulaTemplateId())
                .forecastId(request.getForecastId())
                .totalKg(result.totalKg())
                .totalCost(result.totalCost())
                .algorithmVersion(result.algorithmVersion())
                .nutrientSummaryJson(serializeNutrientSummary(result.nutrientSummary()))
                .createdByUserId(userId)
                .build();

        Formulation saved;
        try {
            saved = formulationRepository.saveAndFlush(formulation);
        } catch (DataIntegrityViolationException e) {
            if (isFormulationNameViolation(e)) {
                throw new BusinessException(
                        "A formulation with the name '" + request.getName()
                                + "' already exists on this farm");
            }
            throw e;
        }

        List<FormulationLine> lines = new ArrayList<>(result.lines().size());
        for (FormulationLineResult lr : result.lines()) {
            String name = nameById.get(lr.ingredientId());
            if (name == null) {
                throw new ResourceNotFoundException(
                        "Ingredient name lookup failed for " + lr.ingredientId());
            }
            BigDecimal lineCost = lr.unitCost() == null
                    ? BigDecimal.ZERO
                    : lr.unitCost().multiply(lr.quantityInStockUnit());
            lines.add(FormulationLine.builder()
                    .formulationId(saved.getId())
                    .ingredientId(lr.ingredientId())
                    .ingredientName(name)
                    .quantityInStockUnit(lr.quantityInStockUnit())
                    .percentage(lr.percentage())
                    .unitCost(lr.unitCost())
                    .lineCost(lineCost)
                    .crudeProteinPct(cpById.get(lr.ingredientId()))
                    .build());
        }
        lineRepository.saveAll(lines);

        log.info("Formulation {} computed (mode={}, algorithm={}, totalKg={}, lines={}, "
                        + "forecast={}, optimizer={})",
                saved.getId(), saved.getMode(), saved.getAlgorithmVersion(),
                saved.getTotalKg(), lines.size(), saved.getForecastId(),
                optimizationInput != null);

        return new Computed(saved, lines);
    }

    private BigDecimal computeBlendCp(List<FormulationLine> lines) {
        if (lines == null || lines.isEmpty()) return null;

        List<FormulationCpCalculator.Line> cpLines = lines.stream()
                .filter(l -> l.getPercentage() != null && l.getPercentage().signum() > 0)
                .map(l -> new FormulationCpCalculator.Line(l.getPercentage(), l.getCrudeProteinPct()))
                .toList();
        if (cpLines.isEmpty()) return null;
        return cpCalculator.weightedAverageCp(cpLines);
    }

    private String serializeNutrientSummary(Map<String, BigDecimal> summary) {
        if (summary == null || summary.isEmpty()) return null;
        return jsonSerializer.serialize(summary);
    }

    private static boolean isFormulationNameViolation(DataIntegrityViolationException e) {
        String msg = e.getMostSpecificCause().getMessage();
        return msg != null && msg.contains("ux_formulation_farm_name_live");
    }

    private record Computed(Formulation formulation, List<FormulationLine> lines) {}
}