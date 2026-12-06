package com.agriva.fishery.service.impl;

import com.agriva.fishery.mapper.FisheryOpsMapper;
import com.agriva.fishery.model.dto.request.MortalityRequest;
import com.agriva.fishery.model.dto.request.VoidMortalityRequest;
import com.agriva.fishery.model.dto.response.MortalityResponse;
import com.agriva.fishery.model.entity.MortalityRecord;
import com.agriva.fishery.model.entity.Pond;
import com.agriva.fishery.repository.MortalityRecordRepository;
import com.agriva.fishery.repository.PondRepository;
import com.agriva.fishery.service.MortalityService;
import com.agriva.fishery.service.PondStockService;
import com.agriva.fishery.util.SpeciesNormalizer;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.PondNotFoundException;
import com.agriva.shared.exception.ResourceNotFoundException;
import com.agriva.shared.port.PersonnelLookupPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.PrintWriter;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class MortalityServiceImpl implements MortalityService {

    private final MortalityRecordRepository mortalityRepository;
    private final PondRepository pondRepository;
    private final PondStockService pondStockService;
    private final FisheryOpsMapper mapper;
    private final PersonnelLookupPort personnelLookupPort;

    @Override
    @Transactional
    public MortalityResponse record(UUID pondId, MortalityRequest request,
                                    UUID farmId, UUID userId) {
        Pond pond = pondRepository.findByIdAndFarmIdLive(pondId, farmId)
                .orElseThrow(() -> new PondNotFoundException("Pond not found with ID: " + pondId));
        if (!pond.isActive()) {
            throw new BusinessException("Pond is inactive. Reactivate before recording mortality.");
        }

        String species = SpeciesNormalizer.normalize(request.getSpecies());

        pondStockService.decrementForMortality(
                pond, species, request.getQuantity(),
                request.getRecordedAt(), request.getSuspectedCause(),
                userId, null);

        MortalityRecord saved = mortalityRepository.save(MortalityRecord.builder()
                .farmId(farmId)
                .pondId(pond.getId())
                .species(species)
                .quantity(request.getQuantity())
                .recordedAt(request.getRecordedAt())
                .suspectedCause(request.getSuspectedCause())
                .recordedByUserId(userId)
                .build());

        log.info("Mortality {} recorded for pond {} — {} {} died",
                saved.getId(), pondId, request.getQuantity(), species);
        return mapper.toResponse(saved, resolveName(userId));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MortalityResponse> listForPond(UUID pondId, UUID farmId, Pageable pageable) {
        pondRepository.findByIdAndFarmIdLive(pondId, farmId)
                .orElseThrow(() -> new PondNotFoundException("Pond not found with ID: " + pondId));
        Page<MortalityRecord> page = mortalityRepository.findByPondId(pondId, pageable);
        Map<UUID, String> names = resolveNames(
                page.getContent().stream().map(MortalityRecord::getRecordedByUserId)
                        .filter(Objects::nonNull).collect(Collectors.toSet()));
        return page.map(m -> mapper.toResponse(m, names.get(m.getRecordedByUserId())));
    }

    @Override
    @Transactional
    public MortalityResponse voidMortality(UUID pondId, UUID mortalityId,
                                           VoidMortalityRequest request,
                                           UUID farmId, UUID userId) {
        Pond pond = pondRepository.findByIdAndFarmIdLive(pondId, farmId)
                .orElseThrow(() -> new PondNotFoundException("Pond not found with ID: " + pondId));

        MortalityRecord record = mortalityRepository.findById(mortalityId)
                .filter(m -> m.getFarmId().equals(farmId)
                        && m.getPondId().equals(pond.getId()))
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Mortality record not found: " + mortalityId));

        if (record.getVoidedAt() != null) {
            throw new BusinessException("Mortality record is already voided");
        }
        String reason = request.getReason() == null ? null : request.getReason().trim();
        if (reason == null || reason.length() < 4) {
            throw new BusinessException("Void reason must be 4-500 characters");
        }

        pondStockService.restoreForMortalityVoid(
                pond, record.getSpecies(), record.getQuantity(),
                record.getRecordedAt(), reason, userId, record.getId());

        record.setVoidedAt(LocalDateTime.now());
        record.setVoidReason(reason);
        record.setVoidedByUserId(userId);
        mortalityRepository.save(record);

        log.info("Voided mortality {} on pond {} ({} {} restored)",
                mortalityId, pondId, record.getQuantity(), record.getSpecies());
        return mapper.toResponse(record, resolveName(record.getRecordedByUserId()));
    }

    @Override
    @Transactional(readOnly = true)
    public void exportToCsv(UUID farmId, PrintWriter writer, LocalDate from, LocalDate to) {
        writer.println("ID,Date,Pond ID,Species,Quantity,Suspected Cause,Voided,Recorded By");
        Page<MortalityRecord> page = mortalityRepository.findByFarmId(farmId, Pageable.unpaged());
        Map<UUID, String> names = resolveNames(
                page.getContent().stream().map(MortalityRecord::getRecordedByUserId)
                        .filter(Objects::nonNull).collect(Collectors.toSet()));
        for (MortalityRecord m : page.getContent()) {
            if (from != null && m.getRecordedAt().isBefore(from)) continue;
            if (to != null && m.getRecordedAt().isAfter(to)) continue;
            String by = m.getRecordedByUserId() == null
                    ? "N/A"
                    : names.getOrDefault(m.getRecordedByUserId(), "deleted-user");
            writer.printf("%s,%s,%s,%s,%s,%s,%s,%s%n",
                    m.getId(),
                    m.getRecordedAt(),
                    m.getPondId(),
                    escapeCsv(m.getSpecies()),
                    m.getQuantity(),
                    escapeCsv(m.getSuspectedCause()),
                    m.getVoidedAt() != null,
                    escapeCsv(by));
        }
    }

    private String resolveName(UUID userId) {
        if (userId == null) return "N/A";
        return personnelLookupPort.findByUserId(userId)
                .map(PersonnelLookupPort.PersonnelInfo::name)
                .orElse("deleted-user");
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

    private static String escapeCsv(String v) {
        if (v == null) return "";
        return v.contains(",") || v.contains("\"") || v.contains("\n")
                ? "\"" + v.replace("\"", "\"\"") + "\""
                : v;
    }
}