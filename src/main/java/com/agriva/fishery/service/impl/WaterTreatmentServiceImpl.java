package com.agriva.fishery.service.impl;

import com.agriva.fishery.model.dto.request.WaterTreatmentRequest;
import com.agriva.fishery.model.dto.response.WaterTreatmentResponse;
import com.agriva.fishery.model.entity.Pond;
import com.agriva.fishery.model.entity.WaterTreatment;
import com.agriva.fishery.repository.PondRepository;
import com.agriva.fishery.repository.WaterTreatmentRepository;
import com.agriva.fishery.service.CostBookingService;
import com.agriva.fishery.service.WaterTreatmentService;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class WaterTreatmentServiceImpl implements WaterTreatmentService {

    private final WaterTreatmentRepository repository;
    private final PondRepository pondRepository;
    private final CostBookingService costBookingService;
    private final FarmClock farmClock;

    @Override
    @Transactional
    public WaterTreatmentResponse record(UUID pondId, WaterTreatmentRequest req, UUID farmId, UUID userId) {
        Pond pond = pondRepository.findByIdAndFarmIdLive(pondId, farmId)
                .orElseThrow(() -> new PondNotFoundException("Pond not found: " + pondId));
        if (!pond.isActive()) throw new BusinessException("Pond is inactive");

        // Use farmClock to get the local date for validation
        LocalDate today = farmClock.today(farmId);
        if (req.getAppliedAt().toLocalDate().isAfter(today)) {
            throw new BusinessException("Applied time cannot be in the future");
        }

        WaterTreatment saved = repository.save(WaterTreatment.builder()
                .farmId(farmId).pondId(pondId)
                .treatmentType(req.getTreatmentType())
                .productName(req.getProductName())
                .dose(req.getDose())
                .doseUnit(req.getDoseUnit())
                .purpose(req.getPurpose())
                .appliedAt(req.getAppliedAt())
                .withdrawalDays(req.getWithdrawalDays())
                .appliedByUserId(userId)
                .build());

        if (req.getCost() != null && req.getCost().getAmount() != null) {
            costBookingService.createOrUpdate(farmId, pondId, "WATER_TREATMENT",
                    saved.getId(), req.getCost().getAmount(), req.getCost().getCurrency());
            saved.setCostAmount(req.getCost().getAmount());
            saved.setCostCurrency(req.getCost().getCurrency().name());
            saved.setCostBookingStatus("UNBOOKED");
            repository.save(saved);
        }

        log.info("Water treatment {} recorded for pond {} type={}", saved.getId(), pondId, req.getTreatmentType());
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<WaterTreatmentResponse> list(UUID pondId, UUID farmId, Pageable pageable) {
        pondRepository.findByIdAndFarmIdLive(pondId, farmId)
                .orElseThrow(() -> new PondNotFoundException("Pond not found: " + pondId));
        return repository.findByPondId(pondId).stream()
                .skip(pageable.getOffset()).limit(pageable.getPageSize())
                .map(this::toResponse)
                .collect(java.util.stream.Collectors.collectingAndThen(
                        java.util.stream.Collectors.toList(),
                        list -> new org.springframework.data.domain.PageImpl<>(list, pageable, list.size())));
    }

    @Override
    @Transactional
    public WaterTreatmentResponse voidTreatment(UUID pondId, UUID id, String reason, UUID farmId, UUID userId) {
        WaterTreatment t = repository.findByIdAndFarmId(id, farmId)
                .filter(x -> x.getPondId().equals(pondId))
                .orElseThrow(() -> new ResourceNotFoundException("Treatment not found: " + id));
        if (t.getVoidedAt() != null) throw new BusinessException("Already voided");
        if (reason == null || reason.trim().length() < 4) throw new BusinessException("Reason must be 4+ chars");
        t.setVoidedAt(LocalDateTime.now());
        t.setVoidReason(reason.trim());
        repository.save(t);
        return toResponse(t);
    }

    private WaterTreatmentResponse toResponse(WaterTreatment t) {
        LocalDateTime endsAt = t.withdrawalEndsAt();
        boolean inWithdrawal = t.getVoidedAt() == null && endsAt != null
                && LocalDateTime.now().isBefore(endsAt);
        return WaterTreatmentResponse.builder()
                .id(t.getId()).pondId(t.getPondId())
                .treatmentType(t.getTreatmentType())
                .productName(t.getProductName())
                .dose(t.getDose()).doseUnit(t.getDoseUnit())
                .purpose(t.getPurpose())
                .appliedAt(t.getAppliedAt())
                .withdrawalDays(t.getWithdrawalDays())
                .withdrawalEndsAt(endsAt)
                .inWithdrawal(inWithdrawal)
                .costAmount(t.getCostAmount())
                .costCurrency(t.getCostCurrency())
                .costBookingStatus(t.getCostBookingStatus())
                .voided(t.getVoidedAt() != null)
                .voidReason(t.getVoidReason())
                .createdAt(t.getCreatedAt())
                .build();
    }
}