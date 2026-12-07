package com.agriva.fishery.controller;

import com.agriva.fishery.config.ConditionalOnFishery;
import com.agriva.fishery.model.entity.PondEquipment;
import com.agriva.fishery.repository.PondEquipmentRepository;
import com.agriva.fishery.repository.PondRepository;
import com.agriva.shared.exception.PondNotFoundException;
import com.agriva.shared.exception.ResourceNotFoundException;
import com.agriva.shared.models.dto.PageResponse;
import com.agriva.shared.security.AuthenticatedUser;
import jakarta.validation.Valid;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/fishery/equipment")
@RequiredArgsConstructor
@ConditionalOnFishery(capability = "equipment")
public class EquipmentController {

    private final PondEquipmentRepository equipmentRepository;
    private final PondRepository pondRepository;

    @Data
    public static class EquipmentRequest {
        private UUID pondId;
        private String name;
        private String equipmentType;
        private BigDecimal powerKw;
        private BigDecimal purchaseCost;
        private String purchaseCurrency;
        private LocalDate purchaseDate;
        private Integer depreciationMonths;
        private LocalDate nextServiceOn;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<PondEquipment> create(
            @AuthenticationPrincipal AuthenticatedUser u,
            @Valid @RequestBody EquipmentRequest request) {
        if (request.getPondId() != null) {
            pondRepository.findByIdAndFarmIdLive(request.getPondId(), u.farmId())
                    .orElseThrow(() -> new PondNotFoundException("Pond not found: " + request.getPondId()));
        }

        PondEquipment equipment = PondEquipment.builder()
                .farmId(u.farmId())
                .pondId(request.getPondId())
                .name(request.getName())
                .equipmentType(request.getEquipmentType())
                .powerKw(request.getPowerKw())
                .purchaseCost(request.getPurchaseCost())
                .purchaseCurrency(request.getPurchaseCurrency())
                .purchaseDate(request.getPurchaseDate())
                .depreciationMonths(request.getDepreciationMonths())
                .nextServiceOn(request.getNextServiceOn())
                .status("ACTIVE")
                .createdByUserId(u.userId())
                .build();

        return ResponseEntity.status(HttpStatus.CREATED).body(equipmentRepository.save(equipment));
    }

    @GetMapping
    public ResponseEntity<PageResponse<PondEquipment>> list(
            @AuthenticationPrincipal AuthenticatedUser u,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Page<PondEquipment> result = equipmentRepository.findByFarmIdAndVoidedAtIsNull(
                u.farmId(), PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt")));
        return ResponseEntity.ok(PageResponse.of(result));
    }

    @GetMapping("/{id}")
    public ResponseEntity<PondEquipment> getOne(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id) {
        PondEquipment equipment = equipmentRepository.findByIdAndFarmIdAndVoidedAtIsNull(id, u.farmId())
                .orElseThrow(() -> new ResourceNotFoundException("Equipment not found: " + id));
        return ResponseEntity.ok(equipment);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<PondEquipment> update(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id,
            @Valid @RequestBody EquipmentRequest request) {
        PondEquipment equipment = equipmentRepository.findByIdAndFarmIdAndVoidedAtIsNull(id, u.farmId())
                .orElseThrow(() -> new ResourceNotFoundException("Equipment not found: " + id));

        if (request.getPondId() != null && !request.getPondId().equals(equipment.getPondId())) {
            pondRepository.findByIdAndFarmIdLive(request.getPondId(), u.farmId())
                    .orElseThrow(() -> new PondNotFoundException("Pond not found: " + request.getPondId()));
            equipment.setPondId(request.getPondId());
        }

        equipment.setName(request.getName());
        equipment.setEquipmentType(request.getEquipmentType());
        equipment.setPowerKw(request.getPowerKw());
        equipment.setPurchaseCost(request.getPurchaseCost());
        equipment.setPurchaseCurrency(request.getPurchaseCurrency());
        equipment.setPurchaseDate(request.getPurchaseDate());
        equipment.setDepreciationMonths(request.getDepreciationMonths());
        equipment.setNextServiceOn(request.getNextServiceOn());

        return ResponseEntity.ok(equipmentRepository.save(equipment));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id) {
        PondEquipment equipment = equipmentRepository.findByIdAndFarmIdAndVoidedAtIsNull(id, u.farmId())
                .orElseThrow(() -> new ResourceNotFoundException("Equipment not found: " + id));

        equipment.setVoidedAt(LocalDateTime.now());
        equipment.setStatus("DELETED");
        equipmentRepository.save(equipment);

        return ResponseEntity.noContent().build();
    }
}