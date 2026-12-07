package com.agriva.fishery.controller;

import com.agriva.fishery.config.ConditionalOnFishery;
import com.agriva.fishery.model.dto.request.WaterTreatmentRequest;
import com.agriva.fishery.model.dto.response.WaterTreatmentResponse;
import com.agriva.fishery.service.UnifiedWithdrawalService;
import com.agriva.fishery.service.WaterTreatmentService;
import com.agriva.shared.models.dto.PageResponse;
import com.agriva.shared.security.AuthenticatedUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/fishery/ponds/{pondId}/water/treatments")
@RequiredArgsConstructor
@ConditionalOnFishery(capability = "water")
public class WaterTreatmentController {

    private final WaterTreatmentService service;
    private final UnifiedWithdrawalService unifiedWithdrawal;

    @PostMapping
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<WaterTreatmentResponse> record(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID pondId,
            @Valid @RequestBody WaterTreatmentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.record(pondId, request, u.farmId(), u.userId()));
    }

    @GetMapping
    public ResponseEntity<PageResponse<WaterTreatmentResponse>> list(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID pondId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(PageResponse.of(service.list(pondId, u.farmId(),
                PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "appliedAt")))));
    }

    @PostMapping("/{id}/void")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<WaterTreatmentResponse> voidTreatment(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID pondId,
            @PathVariable UUID id,
            @RequestParam String reason) {
        return ResponseEntity.ok(service.voidTreatment(pondId, id, reason, u.farmId(), u.userId()));
    }

    @GetMapping("/active-withdrawals")
    public ResponseEntity<List<UnifiedWithdrawalService.WithdrawalSource>> activeWithdrawals(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID pondId,
            @RequestParam String species) {
        return ResponseEntity.ok(unifiedWithdrawal.activeWithdrawals(u.farmId(), pondId, species, java.time.LocalDate.now()));
    }
}