package com.agriva.fishery.controller;

import com.agriva.fishery.config.ConditionalOnFishery;
import com.agriva.fishery.model.dto.response.FisheryEconomicsResponse;
import com.agriva.fishery.service.FisheryEconomicsService;
import com.agriva.shared.security.AuthenticatedUser;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/fishery/ponds/{pondId}/economics")
@RequiredArgsConstructor
@Validated
@ConditionalOnFishery
public class FisheryEconomicsController {

    private final FisheryEconomicsService economicsService;

    @GetMapping
    public ResponseEntity<FisheryEconomicsResponse> economics(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID pondId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(economicsService.compute(pondId, u.farmId(), from, to));
    }
}