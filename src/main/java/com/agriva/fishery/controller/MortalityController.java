package com.agriva.fishery.controller;

import com.agriva.fishery.config.ConditionalOnFishery;
import com.agriva.fishery.model.dto.request.MortalityRequest;
import com.agriva.fishery.model.dto.request.VoidMortalityRequest;
import com.agriva.fishery.model.dto.response.MortalityResponse;
import com.agriva.fishery.service.MortalityService;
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
@RequestMapping("/api/v1/fishery/ponds/{pondId}/mortality")
@RequiredArgsConstructor
@Validated
@ConditionalOnFishery(capability = "mortality")
public class MortalityController {

    private final MortalityService mortalityService;

    @PostMapping
    @PreAuthorize("@fisheryAuthorization.canRecordMortality(authentication.principal)")
    public ResponseEntity<MortalityResponse> record(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID pondId,
            @Valid @RequestBody MortalityRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(mortalityService.record(pondId, request, u.farmId(), u.userId()));
    }

    @GetMapping
    public ResponseEntity<PageResponse<MortalityResponse>> list(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID pondId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ResponseEntity.ok(PageResponse.of(mortalityService.listForPond(
                pondId, u.farmId(),
                PageRequest.of(page, size,
                        Sort.by(Sort.Direction.DESC, "recordedAt")
                                .and(Sort.by(Sort.Direction.DESC, "createdAt"))))));
    }

    @PostMapping("/{mortalityId}/void")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<MortalityResponse> voidMortality(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID pondId,
            @PathVariable UUID mortalityId,
            @Valid @RequestBody VoidMortalityRequest request) {
        return ResponseEntity.ok(mortalityService.voidMortality(
                pondId, mortalityId, request, u.farmId(), u.userId()));
    }
}