package com.agriva.fishery.controller;

import com.agriva.fishery.config.ConditionalOnFishery;
import com.agriva.fishery.model.dto.request.GrowthSampleRequest;
import com.agriva.fishery.model.dto.response.GrowthSampleResponse;
import com.agriva.fishery.service.GrowthSampleService;
import com.agriva.shared.models.dto.PageResponse;
import com.agriva.shared.security.AuthenticatedUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/fishery/ponds/{pondId}/samples")
@RequiredArgsConstructor
@Validated
@ConditionalOnFishery(capability = "growth-samples")
public class GrowthSampleController {

    private final GrowthSampleService growthSampleService;

    @PostMapping
    @PreAuthorize("@fisheryAuthorization.canRecordGrowthSample(authentication.principal)")
    public ResponseEntity<GrowthSampleResponse> record(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID pondId,
            @Valid @RequestBody GrowthSampleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(growthSampleService.record(pondId, request, u.farmId(), u.userId()));
    }

    @GetMapping
    public ResponseEntity<PageResponse<GrowthSampleResponse>> list(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID pondId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ResponseEntity.ok(PageResponse.of(growthSampleService.listForPond(
                pondId, u.farmId(),
                PageRequest.of(page, size,
                        Sort.by(Sort.Direction.DESC, "sampledAt")
                                .and(Sort.by(Sort.Direction.DESC, "createdAt"))))));
    }
}