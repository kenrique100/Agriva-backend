
package com.agriva.farming.controller;

import com.agriva.farming.model.dto.requests.HarvestRequest;
import com.agriva.farming.model.dto.response.HarvestResponse;
import com.agriva.farming.services.HarvestService;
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

@RestController("farmingHarvestController")
@RequestMapping("/api/v1/crops/cycles/{cycleId}/harvests")
@RequiredArgsConstructor
public class HarvestController {

    private final HarvestService harvestService;

    @GetMapping
    public ResponseEntity<List<HarvestResponse>> list(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID cycleId
    ) {
        return ResponseEntity.ok(
                harvestService.getHarvests(cycleId, user.farmId())
        );
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<HarvestResponse> log(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID cycleId,
            @Valid @RequestBody HarvestRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                harvestService.logHarvest(cycleId, request, user.farmId())
        );
    }

    @PutMapping("/{harvestId}")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<HarvestResponse> update(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID cycleId,
            @PathVariable UUID harvestId,
            @Valid @RequestBody HarvestRequest request
    ) {
        return ResponseEntity.ok(
                harvestService.updateHarvest(
                        cycleId,
                        harvestId,
                        request,
                        user.farmId()
                )
        );
    }

    @DeleteMapping("/{harvestId}")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID cycleId,
            @PathVariable UUID harvestId
    ) {
        harvestService.deleteHarvest(
                cycleId,
                harvestId,
                user.farmId()
        );

        return ResponseEntity.noContent().build();
    }
}
