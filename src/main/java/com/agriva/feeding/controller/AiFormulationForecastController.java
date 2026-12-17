package com.agriva.feeding.controller;

import com.agriva.feeding.model.dto.request.AiFormulationForecastRequest;
import com.agriva.feeding.model.dto.request.ProduceFeedFromAiForecastRequest;
import com.agriva.feeding.model.dto.response.AiFormulationForecastResponse;
import com.agriva.feeding.model.dto.response.ProduceFeedFromAiForecastResponse;
import com.agriva.feeding.service.AiFormulationForecastService;
import com.agriva.shared.models.dto.PageResponse;
import com.agriva.shared.security.AuthenticatedUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/feeding/formulation-forecasts")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "agriva.feeding.ai.enabled", havingValue = "true", matchIfMissing = true)
public class AiFormulationForecastController {

    private final AiFormulationForecastService forecastService;

    @PostMapping
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<AiFormulationForecastResponse> request(
            @AuthenticationPrincipal AuthenticatedUser u,
            @Valid @RequestBody AiFormulationForecastRequest request) {
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(forecastService.requestForecast(request, u.farmId(), u.userId()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AiFormulationForecastResponse> get(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id) {
        return ResponseEntity.ok(forecastService.get(id, u.farmId()));
    }

    @GetMapping
    public ResponseEntity<PageResponse<AiFormulationForecastResponse>> list(
            @AuthenticationPrincipal AuthenticatedUser u,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(PageResponse.of(forecastService.list(
                u.farmId(), PageRequest.of(page, Math.min(size, 100),
                        Sort.by(Sort.Direction.DESC, "createdAt")))));
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<AiFormulationForecastResponse> approve(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id) {
        return ResponseEntity.ok(forecastService.approve(id, u.farmId(), u.userId()));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<AiFormulationForecastResponse> reject(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id,
            @RequestParam(required = false) String reason) {
        return ResponseEntity.ok(forecastService.reject(id, u.farmId(), u.userId(), reason));
    }

    @PostMapping("/{id}/retry")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<AiFormulationForecastResponse> retry(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id) {
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(forecastService.retry(id, u.farmId(), u.userId()));
    }

    @PostMapping("/{id}/produce-feed")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<ProduceFeedFromAiForecastResponse> produceFeed(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody ProduceFeedFromAiForecastRequest request) {
        ProduceFeedFromAiForecastResponse resp = forecastService.produceFromAiForecast(
                id, request, u.farmId(), u.userId(), idempotencyKey);
        HttpStatus status = resp.isReplayed() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status).body(resp);
    }
}