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
import com.agriva.fishery.service.CostBookingService;
import com.agriva.fishery.service.TreatmentService;
import com.agriva.fishery.util.FisheryCsvExporter;
import com.agriva.fishery.util.FisheryPersonnelResolver;
import com.agriva.fishery.util.SpeciesNormalizer;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.PondNotFoundException;
import com.agriva.shared.exception.ResourceNotFoundException;
import com.agriva.shared.utils.FarmClock;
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
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class TreatmentServiceImpl implements TreatmentService {

    private final TreatmentRepository treatmentRepository;
    private final PondRepository pondRepository;
    private final FisheryOpsMapper mapper;
    private final FisheryPersonnelResolver personnelResolver;
    private final FarmClock farmClock;
    private final CostBookingService costBookingService;

    @Override
    @Transactional
    public TreatmentResponse record(UUID pondId, TreatmentRequest request,
                                    UUID farmId, UUID userId) {
        Pond pond = pondRepository.findByIdAndFarmIdLive(pondId, farmId)
                .orElseThrow(() -> new PondNotFoundException("Pond not found with ID: " + pondId));
        if (!pond.isActive()) {
            throw new BusinessException("Pond is inactive. Reactivate it before recording a treatment.");
        }

        String species = SpeciesNormalizer.normalize(request.getSpecies());

        LocalDate administeredAt = request.getAdministeredAt() != null
                ? request.getAdministeredAt() : farmClock.today(farmId);
        if (administeredAt.isAfter(farmClock.today(farmId))) {
            throw new BusinessException("Treatment date cannot be in the future");
        }

        Treatment saved = treatmentRepository.save(Treatment.builder()
                .farmId(farmId).pondId(pond.getId()).species(species)
                .medicationName(request.getMedicationName().trim())
                .dosage(request.getDosage())
                .dosageUnit(request.getDosageUnit().trim())
                .administeredAt(administeredAt)
                .withdrawalDays(request.getWithdrawalDays())
                .administeredByUserId(userId).notes(request.getNotes()).build());

        if (request.getCost() != null && request.getCost().getAmount() != null) {
            costBookingService.createOrUpdate(farmId, pondId, "VETERINARY_MEDICATION",
                    saved.getId(), request.getCost().getAmount(), request.getCost().getCurrency());
        }

        log.info("Treatment {} recorded for pond {} ({} {} {}{})",
                saved.getId(), pondId, request.getDosage(), request.getDosageUnit(),
                request.getMedicationName(),
                request.getWithdrawalDays() != null
                        ? " withdrawalDays=" + request.getWithdrawalDays() : "");
        return mapper.toResponse(saved, personnelResolver.resolveName(userId));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TreatmentResponse> listForPond(UUID pondId, UUID farmId, Pageable pageable) {
        pondRepository.findByIdAndFarmIdLive(pondId, farmId)
                .orElseThrow(() -> new PondNotFoundException("Pond not found with ID: " + pondId));
        Page<Treatment> page = treatmentRepository.findByPondId(pondId, pageable);
        Map<UUID, String> names = personnelResolver.resolveNames(
                page.getContent().stream().map(Treatment::getAdministeredByUserId)
                        .filter(Objects::nonNull).collect(Collectors.toSet()));
        return page.map(t -> mapper.toResponse(t, names.get(t.getAdministeredByUserId())));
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
        return mapper.toResponse(saved, personnelResolver.resolveName(saved.getAdministeredByUserId()));
    }

    @Override
    @Transactional(readOnly = true)
    public WithdrawalResponse getActiveWithdrawals(UUID pondId, UUID farmId) {
        pondRepository.findByIdAndFarmIdLive(pondId, farmId)
                .orElseThrow(() -> new PondNotFoundException("Pond not found with ID: " + pondId));

        LocalDate today = farmClock.today(farmId);
        List<Treatment> candidates = treatmentRepository.findActiveWithdrawalCandidates(pondId);

        List<Treatment> active = new ArrayList<>();
        LocalDate earliest = null;
        for (Treatment t : candidates) {
            LocalDate endsOn = FisheryOpsMapper.computeWithdrawalEndsOn(t);
            if (endsOn == null) continue;
            if (t.getAdministeredAt().isAfter(today)) continue;
            if (!today.isBefore(endsOn)) continue;
            active.add(t);
            if (earliest == null || endsOn.isBefore(earliest)) earliest = endsOn;
        }

        Map<UUID, String> names = personnelResolver.resolveNames(
                active.stream().map(Treatment::getAdministeredByUserId)
                        .filter(Objects::nonNull).collect(Collectors.toSet()));

        return WithdrawalResponse.builder()
                .pondId(pondId).asOfDate(today)
                .inWithdrawal(!active.isEmpty()).endsOn(earliest)
                .activeCount(active.size())
                .treatments(active.stream()
                        .map(t -> mapper.toResponse(t, names.get(t.getAdministeredByUserId())))
                        .toList())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public void exportToCsv(UUID farmId, PrintWriter writer, LocalDate from, LocalDate to) {
        writer.println("ID,Date,Pond ID,Species,Medication,Dosage,Unit,Withdrawal Days,Withdrawal Ends,Voided,Administered By");
        Page<Treatment> page = treatmentRepository.findByFarmId(farmId, Pageable.unpaged());
        Map<UUID, String> names = personnelResolver.resolveNames(
                page.getContent().stream().map(Treatment::getAdministeredByUserId)
                        .filter(Objects::nonNull).collect(Collectors.toSet()));
        for (Treatment t : page.getContent()) {
            if (from != null && t.getAdministeredAt().isBefore(from)) continue;
            if (to != null && t.getAdministeredAt().isAfter(to)) continue;
            String by = t.getAdministeredByUserId() == null ? "N/A"
                    : names.getOrDefault(t.getAdministeredByUserId(), "deleted-user");
            LocalDate endsOn = FisheryOpsMapper.computeWithdrawalEndsOn(t);
            writer.printf("%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s%n",
                    t.getId(), t.getAdministeredAt(), t.getPondId(),
                    FisheryCsvExporter.escape(t.getSpecies()),
                    FisheryCsvExporter.escape(t.getMedicationName()),
                    t.getDosage(), t.getDosageUnit(),
                    t.getWithdrawalDays() == null ? "" : t.getWithdrawalDays(),
                    endsOn == null ? "" : endsOn,
                    t.getVoidedAt() != null, FisheryCsvExporter.escape(by));
        }
    }
}