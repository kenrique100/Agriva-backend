
package com.agriva.fishery.controller;

import com.agriva.fishery.config.ConditionalOnFishery;
import com.agriva.fishery.mapper.FisheryOpsMapper;
import com.agriva.fishery.model.dto.request.HarvestPaymentRequest;
import com.agriva.fishery.model.dto.request.HarvestRequest;
import com.agriva.fishery.model.dto.request.HarvestVoidRequest;
import com.agriva.fishery.model.dto.response.HarvestResponse;
import com.agriva.fishery.service.PondStockService;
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

@RestController("fisheryHarvestController")
@RequestMapping("/api/v1/fishery/ponds/{pondId}/harvests")
@RequiredArgsConstructor
@Validated
@ConditionalOnFishery
public class HarvestController {

    private final PondStockService pondStockService;
    private final FisheryOpsMapper mapper;

    @PostMapping
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<HarvestResponse> record(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID pondId,
            @Valid @RequestBody HarvestRequest request
    ) {
        var saved = pondStockService.harvest(
                pondId,
                request,
                user.farmId(),
                user.userId()
        );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(mapper.toResponse(saved));
    }

    @GetMapping
    public ResponseEntity<PageResponse<HarvestResponse>> list(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID pondId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return ResponseEntity.ok(
                PageResponse.of(
                        pondStockService.listHarvestsForPond(
                                user.farmId(),
                                pondId,
                                PageRequest.of(
                                        page,
                                        size,
                                        Sort.by(Sort.Direction.DESC, "harvestedAt")
                                                .and(Sort.by(Sort.Direction.DESC, "createdAt"))
                                )
                        )
                )
        );
    }

    @PostMapping("/{harvestId}/payments")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<HarvestResponse> addPayment(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID pondId,
            @PathVariable UUID harvestId,
            @Valid @RequestBody HarvestPaymentRequest request
    ) {
        var saved = pondStockService.addPayment(
                pondId,
                harvestId,
                request,
                user.farmId(),
                user.userId()
        );

        return ResponseEntity.ok(mapper.toResponse(saved));
    }

    @PostMapping("/{harvestId}/void")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<Void> voidHarvest(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID pondId,
            @PathVariable UUID harvestId,
            @Valid @RequestBody HarvestVoidRequest request
    ) {
        pondStockService.voidHarvest(
                pondId,
                harvestId,
                request,
                user.farmId(),
                user.userId()
        );

        return ResponseEntity.noContent().build();
    }
}
