package com.agriva.fishery.controller;

import com.agriva.fishery.config.ConditionalOnFishery;
import com.agriva.fishery.mapper.PondMapper;
import com.agriva.fishery.model.dto.request.AdjustStockRequest;
import com.agriva.fishery.model.dto.request.TransferRequest;
import com.agriva.fishery.model.dto.request.UpdateStockEntryRequest;
import com.agriva.fishery.model.dto.response.PondStockResponse;
import com.agriva.fishery.model.dto.response.TransferResponse;
import com.agriva.fishery.service.PondStockService;
import com.agriva.shared.security.AuthenticatedUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/fishery/ponds/{pondId}")
@RequiredArgsConstructor
@Validated
@ConditionalOnFishery
public class PondStockController {

    private final PondStockService pondStockService;
    private final PondMapper pondMapper;

    @PostMapping("/stock/adjust")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<PondStockResponse> adjust(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID pondId,
            @Valid @RequestBody AdjustStockRequest request) {
        var saved = pondStockService.adjust(pondId, request, u.farmId(), u.userId());
        return ResponseEntity.ok(pondMapper.toStockResponse(saved));
    }

    @PutMapping("/stock/{stockId}")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<PondStockResponse> updateStockEntry(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID pondId,
            @PathVariable UUID stockId,
            @Valid @RequestBody UpdateStockEntryRequest request) {
        var saved = pondStockService.updateStockEntry(
                pondId, stockId, request, u.farmId(), u.userId());
        return ResponseEntity.ok(pondMapper.toStockResponse(saved));
    }

    @PostMapping("/transfers")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<TransferResponse> transfer(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID pondId,
            @Valid @RequestBody TransferRequest request) {
        return ResponseEntity.ok(pondStockService.transfer(
                pondId, request, u.farmId(), u.userId()));
    }
}