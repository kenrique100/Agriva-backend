package com.agriva.farming.controller;

import com.agriva.farming.model.dto.requests.CropActivityRequest;
import com.agriva.farming.model.dto.response.CropActivityResponse;
import com.agriva.farming.services.CropActivityService;
import com.agriva.shared.security.AuthenticatedUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/crops/cycles/{cycleId}/activities")
@RequiredArgsConstructor
public class CropActivityController {

    private final CropActivityService activityService;

    @GetMapping
    public ResponseEntity<List<CropActivityResponse>> list(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID cycleId) {
        return ResponseEntity.ok(activityService.getActivities(cycleId, u.farmId()));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('MASTER','ADMIN','SUB_USER')")
    public ResponseEntity<CropActivityResponse> log(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID cycleId,
            @Valid @RequestBody CropActivityRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                activityService.logActivity(cycleId, req, u.farmId(), u.userId()));
    }

    @PutMapping("/{activityId}")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<CropActivityResponse> update(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID cycleId,
            @PathVariable UUID activityId,
            @Valid @RequestBody CropActivityRequest req) {
        return ResponseEntity.ok(activityService.updateActivity(cycleId, activityId, req, u.farmId()));
    }

    @DeleteMapping("/{activityId}")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID cycleId,
            @PathVariable UUID activityId) {
        activityService.deleteActivity(cycleId, activityId, u.farmId());
        return ResponseEntity.noContent().build();
    }
}