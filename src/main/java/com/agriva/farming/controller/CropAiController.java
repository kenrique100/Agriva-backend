package com.agriva.farming.controller;

import com.agriva.farming.ai.CropAiProvider;
import com.agriva.farming.ai.CropAiService;
import com.agriva.farming.model.dto.requests.DaysToHarvestSuggestionRequest;
import com.agriva.farming.model.dto.requests.HarvestSuggestionRequest;
import com.agriva.farming.model.dto.response.DaysToHarvestSuggestionResponse;
import com.agriva.farming.model.dto.response.HarvestSuggestionResponse;
import com.agriva.farming.repository.FieldRepository;
import com.agriva.farming.utils.CropCycleValidator;
import com.agriva.shared.security.AuthenticatedUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/crops/ai")
@RequiredArgsConstructor
public class CropAiController {

    private final CropAiService aiService;
    private final CropCycleValidator cycleValidator;
    private final FieldRepository fieldRepository;

    @PostMapping("/days-to-harvest")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<DaysToHarvestSuggestionResponse> suggestDays(
            @AuthenticationPrincipal AuthenticatedUser u,
            @Valid @RequestBody DaysToHarvestSuggestionRequest req) {

        CropAiProvider.DaysToHarvestSuggestion s = aiService.suggestDaysToHarvest(
                req.getCropName(), req.getVariety(), req.getCropId(), u.farmId());

        return ResponseEntity.ok(new DaysToHarvestSuggestionResponse(
                s.suggestedDaysToHarvest(), s.confidence(), s.rationale(),
                s.provider(), s.model()));
    }

    @PostMapping("/harvest-date")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<HarvestSuggestionResponse> suggestHarvest(
            @AuthenticationPrincipal AuthenticatedUser u,
            @Valid @RequestBody HarvestSuggestionRequest req) {

        String soilType = null;
        if (req.getFieldId() != null) {
            soilType = fieldRepository.findByIdAndFarmId(req.getFieldId(), u.farmId())
                    .map(f -> f.getSoilType() != null ? f.getSoilType().name() : null)
                    .orElse(null);
        }

        CropAiProvider.HarvestSuggestion s = aiService.suggestHarvestDate(
                req.getCropName(), req.getVariety(), req.getPlantingDate(),
                soilType, req.getCropId(), u.farmId());

        return ResponseEntity.ok(new HarvestSuggestionResponse(
                s.suggestedHarvestDate(), s.suggestedDaysToHarvest(),
                s.confidence(), s.rationale(), s.provider(), s.model()));
    }
}