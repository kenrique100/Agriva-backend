package com.agriva.feeding.controller;

import com.agriva.feeding.mapper.FeedBatchMapper;
import com.agriva.feeding.model.dto.response.FeedBatchResponse;
import com.agriva.feeding.repository.FeedBatchRepository;
import com.agriva.feeding.service.FeedLotService;
import com.agriva.shared.security.AuthenticatedUser;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/feeding/store/lots")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "agriva.feeding.enabled",
        havingValue = "true", matchIfMissing = true)
public class FeedLotController {

    private final FeedLotService feedLotService;
    private final FeedBatchRepository feedBatchRepository;
    private final FeedBatchMapper feedBatchMapper;

    @GetMapping
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<List<FeedBatchResponse>> availableLots(
            @AuthenticationPrincipal AuthenticatedUser u) {
        return ResponseEntity.ok(feedBatchRepository.findAvailableFifo(u.farmId()).stream()
                .map(feedBatchMapper::toResponse).toList());
    }

    @GetMapping("/expired")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<List<FeedBatchResponse>> expiredLots(
            @AuthenticationPrincipal AuthenticatedUser u) {
        return ResponseEntity.ok(feedLotService.expiredLots(u.farmId()).stream()
                .map(feedBatchMapper::toResponse).toList());
    }

    @GetMapping("/remaining")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<BigDecimal> totalRemainingKg(
            @AuthenticationPrincipal AuthenticatedUser u) {
        return ResponseEntity.ok(feedLotService.totalRemainingKg(u.farmId()));
    }
}