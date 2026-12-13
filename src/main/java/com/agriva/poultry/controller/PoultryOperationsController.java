package com.agriva.poultry.controller;

import com.agriva.poultry.model.dto.request.EggRecordRequest;
import com.agriva.poultry.model.dto.request.MortalityRecordRequest;
import com.agriva.poultry.model.dto.request.WeightSampleRequest;
import com.agriva.poultry.model.dto.response.BatchFcrResponse;
import com.agriva.poultry.model.dto.response.EggRecordResponse;
import com.agriva.poultry.model.dto.response.MortalityRecordResponse;
import com.agriva.poultry.model.dto.response.WeightSampleResponse;
import com.agriva.poultry.service.PoultryOperationsService;
import com.agriva.shared.models.dto.PageResponse;
import com.agriva.shared.security.AuthenticatedUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/poultry/batches/{batchId}")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "agriva.poultry.enabled", havingValue = "true", matchIfMissing = true)
public class PoultryOperationsController {

    private final PoultryOperationsService operationsService;

    @PostMapping("/mortality")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<MortalityRecordResponse> recordMortality(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID batchId,
            @Valid @RequestBody MortalityRecordRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(operationsService.recordMortality(batchId, request, u.farmId(), u.userId()));
    }

    @GetMapping("/mortality")
    public ResponseEntity<PageResponse<MortalityRecordResponse>> listMortality(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID batchId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(PageResponse.of(operationsService.listMortality(
                batchId, u.farmId(),
                PageRequest.of(page, Math.min(size, 100),
                        Sort.by(Sort.Direction.DESC, "recordedAt")
                                .and(Sort.by(Sort.Direction.DESC, "createdAt"))))));
    }

    @PostMapping("/weights")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<WeightSampleResponse> recordWeight(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID batchId,
            @Valid @RequestBody WeightSampleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(operationsService.recordWeightSample(batchId, request, u.farmId(), u.userId()));
    }

    @GetMapping("/weights")
    public ResponseEntity<PageResponse<WeightSampleResponse>> listWeights(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID batchId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(PageResponse.of(operationsService.listWeightSamples(
                batchId, u.farmId(),
                PageRequest.of(page, Math.min(size, 100),
                        Sort.by(Sort.Direction.DESC, "sampledAt")
                                .and(Sort.by(Sort.Direction.DESC, "createdAt"))))));
    }

    @PostMapping("/eggs")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<EggRecordResponse> recordEgg(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID batchId,
            @Valid @RequestBody EggRecordRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(operationsService.recordEggProduction(batchId, request, u.farmId(), u.userId()));
    }

    @GetMapping("/eggs")
    public ResponseEntity<PageResponse<EggRecordResponse>> listEggs(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID batchId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(PageResponse.of(operationsService.listEggRecords(
                batchId, u.farmId(),
                PageRequest.of(page, Math.min(size, 100),
                        Sort.by(Sort.Direction.DESC, "recordedAt")
                                .and(Sort.by(Sort.Direction.DESC, "createdAt"))))));
    }

    @GetMapping("/fcr")
    public ResponseEntity<BatchFcrResponse> computeFcr(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID batchId) {
        return ResponseEntity.ok(operationsService.computeFcr(batchId, u.farmId()));
    }
}