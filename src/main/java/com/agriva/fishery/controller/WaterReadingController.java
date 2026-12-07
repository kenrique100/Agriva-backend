package com.agriva.fishery.controller;

import com.agriva.fishery.config.ConditionalOnFishery;
import com.agriva.fishery.model.dto.request.WaterReadingRequest;
import com.agriva.fishery.model.dto.response.WaterReadingResponse;
import com.agriva.fishery.service.WaterReadingService;
import com.agriva.shared.models.dto.PageResponse;
import com.agriva.shared.security.AuthenticatedUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/fishery/ponds/{pondId}/water/readings")
@RequiredArgsConstructor
@ConditionalOnFishery(capability = "water")
public class WaterReadingController {

    private final WaterReadingService service;

    @PostMapping
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<WaterReadingResponse> record(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID pondId,
            @Valid @RequestBody WaterReadingRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.record(pondId, request, u.farmId(), u.userId()));
    }

    @GetMapping
    public ResponseEntity<PageResponse<WaterReadingResponse>> list(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID pondId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(PageResponse.of(service.list(pondId, u.farmId(), from, to,
                PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "measuredAt")))));
    }

    @GetMapping("/latest")
    public ResponseEntity<WaterReadingResponse> latest(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID pondId) {
        return ResponseEntity.ok(service.latest(pondId, u.farmId()));
    }

    @PostMapping("/{readingId}/void")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<Void> voidReading(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID pondId,
            @PathVariable UUID readingId,
            @RequestParam String reason) {
        service.voidReading(pondId, readingId, reason, u.farmId(), u.userId());
        return ResponseEntity.noContent().build();
    }
}