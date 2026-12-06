package com.agriva.fishery.controller;

import com.agriva.fishery.config.ConditionalOnFishery;
import com.agriva.fishery.model.dto.response.FisheryBatchResponse;
import com.agriva.fishery.service.FisheryBatchService;
import com.agriva.shared.models.dto.PageResponse;
import com.agriva.shared.security.AuthenticatedUser;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/fishery/ponds/{pondId}/batches")
@RequiredArgsConstructor
@Validated
@ConditionalOnFishery
public class FisheryBatchController {

    private final FisheryBatchService batchService;

    @GetMapping
    public ResponseEntity<PageResponse<FisheryBatchResponse>> list(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID pondId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ResponseEntity.ok(PageResponse.of(batchService.listForPond(
                u.farmId(), pondId,
                PageRequest.of(page, size,
                        Sort.by(Sort.Direction.ASC, "startDate")
                                .and(Sort.by(Sort.Direction.ASC, "createdAt"))))));
    }
}