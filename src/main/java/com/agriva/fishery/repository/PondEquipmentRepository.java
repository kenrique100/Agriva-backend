package com.agriva.fishery.repository;

import com.agriva.fishery.model.entity.PondEquipment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface PondEquipmentRepository extends JpaRepository<PondEquipment, UUID> {

    Page<PondEquipment> findByFarmIdAndVoidedAtIsNull(UUID farmId, Pageable pageable);

    Optional<PondEquipment> findByIdAndFarmIdAndVoidedAtIsNull(UUID id, UUID farmId);
}