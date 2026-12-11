package com.agriva.farming.repository;

import com.agriva.farming.model.entity.CropActivity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CropActivityRepository extends JpaRepository<CropActivity, UUID> {

    @EntityGraph(attributePaths = {"cropCycle", "cropCycle.crop", "cropCycle.field"})
    List<CropActivity> findByCropCycleIdOrderByActivityDateDesc(UUID cropCycleId);

    @Query("SELECT a FROM CropActivity a WHERE a.id = :id " +
            "AND a.cropCycle.id = :cycleId AND a.farmId = :farmId")
    Optional<CropActivity> findByIdAndCycleIdAndFarmId(
            @Param("id") UUID id,
            @Param("cycleId") UUID cycleId,
            @Param("farmId") UUID farmId);
}