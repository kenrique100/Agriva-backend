package com.agriva.farming.controller;

import com.agriva.farming.model.dto.requests.CropCycleRequest;
import com.agriva.farming.model.dto.response.CropBulkUploadResponse;
import com.agriva.farming.model.dto.response.CropCycleResponse;
import com.agriva.farming.model.dto.response.StagedCropCycleResponse;
import com.agriva.farming.model.enums.CropCycleStatus;
import com.agriva.farming.services.CropCycleService;
import com.agriva.farming.services.CropCycleStagingService;
import com.agriva.shared.models.dto.PageResponse;
import com.agriva.shared.security.AuthenticatedUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/crops/cycles")
@RequiredArgsConstructor
public class CropCycleController {

    private final CropCycleService cycleService;
    private final CropCycleStagingService stagingService;

    public record CycleStatusUpdate(@NotNull CropCycleStatus status) {}

    @GetMapping
    public ResponseEntity<List<CropCycleResponse>> getAll(@AuthenticationPrincipal AuthenticatedUser u) {
        return ResponseEntity.ok(cycleService.getCycles(u.farmId()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<CropCycleResponse> getOne(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id) {
        return ResponseEntity.ok(cycleService.getCycle(id, u.farmId()));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<CropCycleResponse> create(
            @AuthenticationPrincipal AuthenticatedUser u,
            @Valid @RequestBody CropCycleRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(cycleService.createCycle(req, u.farmId()));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<CropCycleResponse> updateStatus(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id,
            @Valid @RequestBody CycleStatusUpdate req) {
        return ResponseEntity.ok(cycleService.updateCycleStatus(id, req.status().name(), u.farmId()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id) {
        cycleService.deleteCycle(id, u.farmId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/bulk", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<CropBulkUploadResponse> bulkUpload(
            @AuthenticationPrincipal AuthenticatedUser u,
            @RequestPart("file") MultipartFile file) {
        return ResponseEntity.accepted().body(
                stagingService.bulkUploadCycles(file, u.farmId(), u.userId(), u.email()));
    }

    @GetMapping("/staging")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<PageResponse<StagedCropCycleResponse>> listStaging(
            @AuthenticationPrincipal AuthenticatedUser u,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(PageResponse.of(stagingService.listStaging(
                u.farmId(), status,
                PageRequest.of(page, Math.min(size, 10),
                        Sort.by(Sort.Direction.DESC, "submittedAt")))));
    }

    @GetMapping("/staging/stats")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<Map<String, Long>> stagingStats(@AuthenticationPrincipal AuthenticatedUser u) {
        return ResponseEntity.ok(stagingService.stagingStats(u.farmId()));
    }
}