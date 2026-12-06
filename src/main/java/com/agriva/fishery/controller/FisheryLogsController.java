package com.agriva.fishery.controller;

import com.agriva.fishery.config.ConditionalOnFishery;
import com.agriva.fishery.mapper.FisheryOpsMapper;
import com.agriva.fishery.model.dto.response.GrowthSampleResponse;
import com.agriva.fishery.model.dto.response.HarvestResponse;
import com.agriva.fishery.model.dto.response.MortalityResponse;
import com.agriva.fishery.model.dto.response.TreatmentResponse;
import com.agriva.fishery.repository.FisheryHarvestRepository;
import com.agriva.fishery.repository.GrowthSampleRepository;
import com.agriva.fishery.repository.MortalityRecordRepository;
import com.agriva.fishery.repository.PondRepository;
import com.agriva.fishery.repository.TreatmentRepository;
import com.agriva.shared.models.dto.PageResponse;
import com.agriva.shared.port.PersonnelLookupPort;
import com.agriva.shared.security.AuthenticatedUser;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/fishery")
@RequiredArgsConstructor
@Validated
@ConditionalOnFishery
public class FisheryLogsController {

    private final MortalityRecordRepository mortalityRepository;
    private final GrowthSampleRepository growthSampleRepository;
    private final TreatmentRepository treatmentRepository;
    private final FisheryHarvestRepository harvestRepository;
    private final PondRepository pondRepository;
    private final FisheryOpsMapper mapper;
    private final PersonnelLookupPort personnelLookupPort;

    @GetMapping("/mortality")
    public ResponseEntity<PageResponse<MortalityResponse>> mortalityLog(
            @AuthenticationPrincipal AuthenticatedUser u,
            @RequestParam(required = false) UUID pondId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        ensurePondBelongsToFarm(u.farmId(), pondId);
        Pageable pageable = PageRequest.of(page, size,
                Sort.by(Sort.Direction.DESC, "recordedAt")
                        .and(Sort.by(Sort.Direction.DESC, "createdAt")));
        Page<com.agriva.fishery.model.entity.MortalityRecord> result =
                mortalityRepository.findByFarmWithFilters(u.farmId(), pondId, from, to, pageable);
        Map<UUID, String> names = resolveNames(
                result.getContent().stream()
                        .map(com.agriva.fishery.model.entity.MortalityRecord::getRecordedByUserId)
                        .filter(Objects::nonNull).collect(Collectors.toSet()));
        return ResponseEntity.ok(PageResponse.of(
                result.map(m -> mapper.toResponse(m, names.get(m.getRecordedByUserId())))));
    }

    @GetMapping("/samples")
    public ResponseEntity<PageResponse<GrowthSampleResponse>> samplesLog(
            @AuthenticationPrincipal AuthenticatedUser u,
            @RequestParam(required = false) UUID pondId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        ensurePondBelongsToFarm(u.farmId(), pondId);
        Pageable pageable = PageRequest.of(page, size,
                Sort.by(Sort.Direction.DESC, "sampledAt")
                        .and(Sort.by(Sort.Direction.DESC, "createdAt")));
        Page<com.agriva.fishery.model.entity.GrowthSample> result =
                growthSampleRepository.findByFarmWithFilters(u.farmId(), pondId, from, to, pageable);
        Map<UUID, String> names = resolveNames(
                result.getContent().stream()
                        .map(com.agriva.fishery.model.entity.GrowthSample::getRecordedByUserId)
                        .filter(Objects::nonNull).collect(Collectors.toSet()));
        return ResponseEntity.ok(PageResponse.of(
                result.map(g -> mapper.toResponse(g, names.get(g.getRecordedByUserId())))));
    }

    @GetMapping("/treatments")
    public ResponseEntity<PageResponse<TreatmentResponse>> treatmentsLog(
            @AuthenticationPrincipal AuthenticatedUser u,
            @RequestParam(required = false) UUID pondId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        ensurePondBelongsToFarm(u.farmId(), pondId);
        Pageable pageable = PageRequest.of(page, size,
                Sort.by(Sort.Direction.DESC, "administeredAt")
                        .and(Sort.by(Sort.Direction.DESC, "createdAt")));
        Page<com.agriva.fishery.model.entity.Treatment> result =
                treatmentRepository.findByFarmWithFilters(u.farmId(), pondId, from, to, pageable);
        Map<UUID, String> names = resolveNames(
                result.getContent().stream()
                        .map(com.agriva.fishery.model.entity.Treatment::getAdministeredByUserId)
                        .filter(Objects::nonNull).collect(Collectors.toSet()));
        return ResponseEntity.ok(PageResponse.of(
                result.map(t -> mapper.toResponse(t, names.get(t.getAdministeredByUserId())))));
    }

    @GetMapping("/harvests")
    public ResponseEntity<PageResponse<HarvestResponse>> harvestsLog(
            @AuthenticationPrincipal AuthenticatedUser u,
            @RequestParam(required = false) UUID pondId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        ensurePondBelongsToFarm(u.farmId(), pondId);
        Pageable pageable = PageRequest.of(page, size,
                Sort.by(Sort.Direction.DESC, "harvestedAt")
                        .and(Sort.by(Sort.Direction.DESC, "createdAt")));
        Page<com.agriva.fishery.model.entity.Harvest> result =
                harvestRepository.findByFarmWithFilters(u.farmId(), pondId, from, to, pageable);
        Map<UUID, String> names = resolveNames(
                result.getContent().stream()
                        .map(com.agriva.fishery.model.entity.Harvest::getCreatedByUserId)
                        .filter(Objects::nonNull).collect(Collectors.toSet()));
        return ResponseEntity.ok(PageResponse.of(
                result.map(h -> mapper.toResponse(h, names.get(h.getCreatedByUserId())))));
    }

    private void ensurePondBelongsToFarm(UUID farmId, UUID pondId) {
        if (pondId == null) return;
        pondRepository.findByIdAndFarmIdLive(pondId, farmId)
                .orElseThrow(() -> new com.agriva.shared.exception.PondNotFoundException(
                        "Pond not found with ID: " + pondId));
    }

    private Map<UUID, String> resolveNames(Collection<UUID> userIds) {
        if (userIds == null || userIds.isEmpty()) return Map.of();
        Set<UUID> distinct = userIds.stream().filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<UUID, String> out = new HashMap<>();
        for (UUID uid : distinct) {
            personnelLookupPort.findByUserId(uid)
                    .ifPresent(p -> out.put(uid, p.name()));
        }
        return out;
    }
}