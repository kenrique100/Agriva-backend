package com.agriva.fishery.repository;

import com.agriva.fishery.model.entity.WaterTreatment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface WaterTreatmentRepository extends JpaRepository<WaterTreatment, UUID> {

    @Query("SELECT t FROM WaterTreatment t WHERE t.id = :id AND t.farmId = :farmId")
    Optional<WaterTreatment> findByIdAndFarmId(@Param("id") UUID id,
                                               @Param("farmId") UUID farmId);

    @Query("SELECT t FROM WaterTreatment t WHERE t.pondId = :pondId AND t.voidedAt IS NULL " +
            "AND t.withdrawalDays IS NOT NULL AND t.withdrawalDays > 0 " +
            "ORDER BY t.appliedAt DESC")
    List<WaterTreatment> findActiveWithdrawalCandidates(@Param("pondId") UUID pondId);

    @Query("SELECT t FROM WaterTreatment t WHERE t.pondId = :pondId AND t.voidedAt IS NULL " +
            "ORDER BY t.appliedAt DESC")
    Page<WaterTreatment> findByPondId(@Param("pondId") UUID pondId, Pageable pageable);
}