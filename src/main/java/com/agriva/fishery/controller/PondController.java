package com.agriva.fishery.controller;

import com.agriva.fishery.config.ConditionalOnFishery;
import com.agriva.fishery.model.dto.request.PondRequest;
import com.agriva.fishery.model.dto.request.PondStatusRequest;
import com.agriva.fishery.model.dto.request.PondStockRequest;
import com.agriva.fishery.model.dto.response.FisheryStatsResponse;
import com.agriva.fishery.model.dto.response.PondResponse;
import com.agriva.fishery.model.dto.response.PondStockResponse;
import com.agriva.fishery.model.dto.response.PondSummaryResponse;
import com.agriva.fishery.service.PondService;
import com.agriva.fishery.service.PondStockService;
import com.agriva.fishery.service.StockUpsertResult;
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

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/fishery/ponds")
@RequiredArgsConstructor
@Validated
@ConditionalOnFishery
public class PondController {

    private final PondService pondService;
    private final PondStockService pondStockService;

    @PostMapping
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<PondResponse> create(
            @AuthenticationPrincipal AuthenticatedUser u,
            @Valid @RequestBody PondRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(pondService.createPond(request, u.farmId(), u.userId()));
    }

    @GetMapping
    public ResponseEntity<PageResponse<PondResponse>> list(
            @AuthenticationPrincipal AuthenticatedUser u,
            @RequestParam(defaultValue = "false") boolean includeStock,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ResponseEntity.ok(PageResponse.of(pondService.listPonds(
                u.farmId(), includeStock,
                PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "name")))));
    }

    @GetMapping("/{id}")
    public ResponseEntity<PondResponse> get(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id) {
        return ResponseEntity.ok(pondService.getPond(id, u.farmId()));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<PondResponse> update(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id,
            @Valid @RequestBody PondRequest request) {
        return ResponseEntity.ok(pondService.updatePond(id, request, u.farmId()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id) {
        pondService.deletePond(id, u.farmId());
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<PondResponse> setStatus(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id,
            @Valid @RequestBody PondStatusRequest request) {
        return ResponseEntity.ok(pondService.setStatus(id, request, u.farmId()));
    }

    @PostMapping("/{id}/stock")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<PondStockResponse> addStock(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id,
            @Valid @RequestBody PondStockRequest request) {
        StockUpsertResult result = pondStockService.addStock(
                id, request, u.farmId(), u.userId());
        return ResponseEntity
                .status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(result.stock());
    }

    @GetMapping("/{id}/stock")
    public ResponseEntity<List<PondStockResponse>> getStock(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id) {
        return ResponseEntity.ok(pondService.getStock(id, u.farmId()));
    }

    @GetMapping("/summaries")
    public ResponseEntity<List<PondSummaryResponse>> getSummaries(
            @AuthenticationPrincipal AuthenticatedUser u) {
        return ResponseEntity.ok(pondService.getSummaries(u.farmId()));
    }

    @GetMapping("/stats")
    public ResponseEntity<FisheryStatsResponse> getStats(
            @AuthenticationPrincipal AuthenticatedUser u) {
        return ResponseEntity.ok(pondService.getFarmStats(u.farmId()));
    }
}