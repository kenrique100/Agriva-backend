package com.agriva.fishery.service.impl;

import com.agriva.fishery.mapper.FisheryOpsMapper;
import com.agriva.fishery.model.dto.request.TreatmentRequest;
import com.agriva.fishery.model.dto.request.VoidTreatmentRequest;
import com.agriva.fishery.model.dto.response.TreatmentResponse;
import com.agriva.fishery.model.dto.response.WithdrawalResponse;
import com.agriva.fishery.model.entity.Pond;
import com.agriva.fishery.model.entity.Treatment;
import com.agriva.fishery.repository.PondRepository;
import com.agriva.fishery.repository.TreatmentRepository;
import com.agriva.fishery.service.TreatmentService;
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
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class TreatmentServiceImpl implements TreatmentService {

    private final TreatmentRepository treatmentRepository;
    private final PondRepository pondRepository;
    private final FisheryOpsMapper mapper;
    private final PersonnelLookupPort personnelLookupPort;

    @Override
    @Transactional
    public TreatmentResponse record(UUID pondId, TreatmentRequest request,
                                    UUID farmId, UUID userId) {
        Pond pond = pondRepository.findByIdAndFarmIdLive(pondId, farmId)
                .orElseThrow(() -> new PondNotFoundException("Pond not found with ID: " + pondId));
        if (!pond.isActive()) {
            throw new BusinessException(
                    "Pond is inactive. Reactivate it before recording a treatment.");
        }

        String species = SpeciesNormalizer.normalize(request.getSpecies());

        Treatment saved = treatmentRepository.save(Treatment.builder()
                .farmId(farmId)
                .pondId(pond.getId())
                .species(species)
                .medicationName(request.getMedicationName().trim())
                .dosage(request.getDosage())
                .dosageUnit(request.getDosageUnit().trim())
                .administeredAt(request.getAdministeredAt())
                .withdrawalDays(request.getWithdrawalDays())
                .administeredByUserId(userId)
                .notes(request.getNotes())
                .build());

        log.info("Treatment {} recorded for pond {} ({} {} {}{})",
                saved.getId(), pondId, request.getDosage(),
                request.getDosageUnit(), request.getMedicationName(),
                request.getWithdrawalDays() != null
                        ? " withdrawalDays=" + request.getWithdrawalDays() : "");
        return mapper.toResponse(saved, resolveName(userId));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TreatmentResponse> listForPond(UUID pondId, UUID farmId, Pageable pageable) {
        pondRepository.findByIdAndFarmIdLive(pondId, farmId)
                .orElseThrow(() -> new PondNotFoundException("Pond not found with ID: " + pondId));
        Page<Treatment> page = treatmentRepository.findByPondId(pondId, pageable);
        Map<UUID, String> names = resolveNames(
                page.getContent().stream().map(Treatment::getAdministeredByUserId)
                        .filter(Objects::nonNull).collect(Collectors.toSet()));
        return page.map(t -> mapper.toResponse(t, names.get(t.getAdministeredByUserId())));
    }

    @Override
    @Deprecated
    @Transactional
    public void delete(UUID pondId, UUID treatmentId, UUID farmId) {
        VoidTreatmentRequest req = new VoidTreatmentRequest();
        req.setReason("Voided via delete");
        voidTreatment(pondId, treatmentId, req, farmId, null);
    }

    @Override
    @Transactional
    public TreatmentResponse voidTreatment(UUID pondId, UUID treatmentId,
                                           VoidTreatmentRequest request,
                                           UUID farmId, UUID userId) {
        Treatment treatment = treatmentRepository.findByIdAndFarmId(treatmentId, farmId)
                .filter(t -> t.getPondId().equals(pondId))
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Treatment not found with ID: " + treatmentId));

        if (treatment.getVoidedAt() != null) {
            throw new BusinessException("Treatment is already voided");
        }
        String reason = request == null || request.getReason() == null
                ? null : request.getReason().trim();
        if (reason == null || reason.length() < 4 || reason.length() > 500) {
            throw new BusinessException("Void reason must be 4-500 characters");
        }

        treatment.setVoidedAt(LocalDateTime.now());
        treatment.setVoidReason(reason);
        treatment.setVoidedByUserId(userId);
        Treatment saved = treatmentRepository.save(treatment);

        log.info("Voided treatment {} on pond {} (reason={})", treatmentId, pondId, reason);
        return mapper.toResponse(saved, resolveName(saved.getAdministeredByUserId()));
    }

    @Override
    @Transactional(readOnly = true)
    public WithdrawalResponse getActiveWithdrawals(UUID pondId, UUID farmId) {
        pondRepository.findByIdAndFarmIdLive(pondId, farmId)
                .orElseThrow(() -> new PondNotFoundException("Pond not found with ID: " + pondId));

        LocalDate today = LocalDate.now();
        List<Treatment> candidates = treatmentRepository.findActiveWithdrawalCandidates(pondId);

        List<Treatment> active = new ArrayList<>();
        LocalDate earliest = null;
        for (Treatment t : candidates) {
            LocalDate endsOn = FisheryOpsMapper.computeWithdrawalEndsOn(t);
            if (endsOn == null) continue;
            if (t.getAdministeredAt().isAfter(today)) continue;
            if (!today.isBefore(endsOn)) continue;
            active.add(t);
            if (earliest == null || endsOn.isBefore(earliest)) {
                earliest = endsOn;
            }
        }

        Map<UUID, String> names = resolveNames(
                active.stream().map(Treatment::getAdministeredByUserId)
                        .filter(Objects::nonNull).collect(Collectors.toSet()));

        return WithdrawalResponse.builder()
                .pondId(pondId)
                .asOfDate(today)
                .inWithdrawal(!active.isEmpty())
                .endsOn(earliest)
                .activeCount(active.size())
                .treatments(active.stream()
                        .map(t -> mapper.toResponse(t, names.get(t.getAdministeredByUserId())))
                        .toList())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public LocalDate activeWithdrawalEndsOn(UUID farmId, UUID pondId,
                                            String species, LocalDate asOf) {
        if (asOf == null) asOf = LocalDate.now();
        String normalized = SpeciesNormalizer.normalize(species);
        if (normalized == null) return null;

        List<Treatment> candidates =
                treatmentRepository.findActiveWithdrawalCandidatesForSpecies(pondId, normalized);

        LocalDate earliest = null;
        for (Treatment t : candidates) {
            LocalDate endsOn = FisheryOpsMapper.computeWithdrawalEndsOn(t);
            if (endsOn == null) continue;
            if (t.getAdministeredAt().isAfter(asOf)) continue;
            if (!asOf.isBefore(endsOn)) continue;
            if (earliest == null || endsOn.isBefore(earliest)) {
                earliest = endsOn;
            }
        }
        return earliest;
    }

    @Override
    @Transactional(readOnly = true)
    public void exportToCsv(UUID farmId, PrintWriter writer, LocalDate from, LocalDate to) {
        writer.println("ID,Date,Pond ID,Species,Medication,Dosage,Unit,Withdrawal Days,Withdrawal Ends,Voided,Administered By");
        Page<Treatment> page = treatmentRepository.findByFarmId(farmId, Pageable.unpaged());
        Map<UUID, String> names = resolveNames(
                page.getContent().stream().map(Treatment::getAdministeredByUserId)
                        .filter(Objects::nonNull).collect(Collectors.toSet()));
        for (Treatment t : page.getContent()) {
            if (from != null && t.getAdministeredAt().isBefore(from)) continue;
            if (to != null && t.getAdministeredAt().isAfter(to)) continue;
            String by = t.getAdministeredByUserId() == null
                    ? "N/A"
                    : names.getOrDefault(t.getAdministeredByUserId(), "deleted-user");
            LocalDate endsOn = FisheryOpsMapper.computeWithdrawalEndsOn(t);
            writer.printf("%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s%n",
                    t.getId(),
                    t.getAdministeredAt(),
                    t.getPondId(),
                    escapeCsv(t.getSpecies()),
                    escapeCsv(t.getMedicationName()),
                    t.getDosage(),
                    t.getDosageUnit(),
                    t.getWithdrawalDays() == null ? "" : t.getWithdrawalDays(),
                    endsOn == null ? "" : endsOn,
                    t.getVoidedAt() != null,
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