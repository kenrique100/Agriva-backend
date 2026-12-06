package com.agriva.fishery.controller;

import com.agriva.fishery.config.ConditionalOnFishery;
import com.agriva.fishery.model.dto.response.FisherySummaryResponse;
import com.agriva.fishery.service.FisherySummaryService;
import com.agriva.shared.security.AuthenticatedUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/fishery/summary")
@RequiredArgsConstructor
@Validated
@ConditionalOnFishery
public class FisherySummaryController {

    private final FisherySummaryService summaryService;

    @GetMapping
    public ResponseEntity<FisherySummaryResponse> summary(
            @AuthenticationPrincipal AuthenticatedUser u) {
        return ResponseEntity.ok(summaryService.summary(u.farmId()));
    }
}