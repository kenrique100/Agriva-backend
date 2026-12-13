package com.agriva.feeding.utils;

import com.agriva.feeding.calculator.FormulationCpCalculator;
import com.agriva.feeding.model.entity.FormulationTemplate;
import com.agriva.feeding.model.entity.FormulationTemplateLine;
import com.agriva.feeding.repository.FormulationTemplateLineRepository;
import com.agriva.feeding.repository.FormulationTemplateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class TemplateCpResolver {

    private final FormulationTemplateRepository templateRepository;
    private final FormulationTemplateLineRepository templateLineRepo;
    private final FormulationCpCalculator cpCalculator;
    private final IngredientCrudeProteinResolver cpResolver;

    public BigDecimal computeBlendCp(UUID farmId, UUID templateId) {
        if (templateId == null) return null;

        FormulationTemplate template = templateRepository
                .findByIdOrSystemForFarm(templateId, farmId)
                .orElse(null);
        if (template == null) return null;

        List<FormulationTemplateLine> templateLines =
                templateLineRepo.findByTemplateId(templateId);
        if (templateLines.isEmpty()) return null;

        Map<String, BigDecimal> cpByLowerName = cpResolver
                .resolveByName(farmId).entrySet().stream()
                .collect(Collectors.toMap(
                        e -> e.getKey().trim().toLowerCase(Locale.ROOT),
                        Map.Entry::getValue, (a, b) -> a));

        List<FormulationCpCalculator.Line> cpLines = new ArrayList<>(templateLines.size());
        for (FormulationTemplateLine line : templateLines) {
            if (line.getPercentage() == null) continue;
            BigDecimal cp = line.getCrudeProteinPct();
            if (cp == null && line.getIngredientName() != null) {
                cp = cpByLowerName.get(line.getIngredientName().trim().toLowerCase(Locale.ROOT));
            }
            if (cp == null) cp = cpResolver.cpForName(line.getIngredientName());
            if (cp == null) continue;
            cpLines.add(new FormulationCpCalculator.Line(line.getPercentage(), cp));
        }
        if (cpLines.isEmpty()) return null;
        return cpCalculator.weightedAverageCp(cpLines);
    }
}