package com.agriva.fishery.controller;

import com.agriva.fishery.config.ConditionalOnFishery;
import com.agriva.fishery.model.dto.response.FisheryReferenceResponse;
import com.agriva.fishery.model.dto.response.PondTypeInfoResponse;
import com.agriva.fishery.model.enums.FishStage;
import com.agriva.fishery.model.enums.PondType;
import com.agriva.fishery.util.FishStageResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/api/v1/fishery/reference")
@RequiredArgsConstructor
@ConditionalOnFishery
public class FisheryReferenceController {

    private static final List<String> SPECIES = List.of(
            "TILAPIA", "CATFISH", "CARP", "TROUT", "OTHER");

    private static final List<String> DOSAGE_UNITS = List.of(
            "mg/L", "g/kg", "ml/L", "ppm", "g", "ml");

    private final FishStageResolver stageResolver;

    @GetMapping
    public ResponseEntity<FisheryReferenceResponse> reference() {
        List<PondTypeInfoResponse> pondTypes = Arrays.stream(PondType.values())
                .map(PondTypeInfoResponse::from)
                .toList();

        List<FisheryReferenceResponse.FishStageInfoResponse> stages = List.of(
                stage(FishStage.FRY,        BigDecimal.ZERO,                    stageResolver.getFryMaxG()),
                stage(FishStage.FINGERLING, stageResolver.getFryMaxG(),         stageResolver.getFingerlingMaxG()),
                stage(FishStage.JUVENILE,   stageResolver.getFingerlingMaxG(),  stageResolver.getJuvenileMaxG()),
                stage(FishStage.GROWER,     stageResolver.getJuvenileMaxG(),    stageResolver.getGrowerMaxG()),
                stage(FishStage.ADULT,      stageResolver.getGrowerMaxG(),      null)
        );

        return ResponseEntity.ok(FisheryReferenceResponse.builder()
                .pondTypes(pondTypes)
                .species(SPECIES)
                .stages(stages)
                .dosageUnits(DOSAGE_UNITS)
                .build());
    }

    private static FisheryReferenceResponse.FishStageInfoResponse stage(
            FishStage stage, BigDecimal minG, BigDecimal maxG) {
        return FisheryReferenceResponse.FishStageInfoResponse.builder()
                .code(stage.name())
                .displayName(stage.getDisplayName())
                .minWeightG(minG)
                .maxWeightG(maxG)
                .build();
    }
}