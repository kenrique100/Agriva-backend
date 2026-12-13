package com.agriva.farming.repository;

import com.agriva.farming.model.entity.CropCycle;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CropCycleRepository extends JpaRepository<CropCycle, UUID> {

    @EntityGraph(attributePaths = {"field", "crop"})
    @Query("SELECT c FROM CropCycle c WHERE c.farmId = :farmId AND c.deletedAt IS NULL")
    List<CropCycle> findByFarmIdLive(@Param("farmId") UUID farmId);

    @EntityGraph(attributePaths = {"field", "crop"})
    @Query("SELECT c FROM CropCycle c WHERE c.id = :id AND c.farmId = :farmId AND c.deletedAt IS NULL")
    Optional<CropCycle> findByIdAndFarmIdLive(@Param("id") UUID id, @Param("farmId") UUID farmId);

    @Query("SELECT CASE WHEN COUNT(c) > 0 THEN TRUE ELSE FALSE END FROM CropCycle c " +
            "WHERE c.field.id = :fieldId AND c.deletedAt IS NULL")
    boolean existsByFieldId(@Param("fieldId") UUID fieldId);

    @Query("SELECT CASE WHEN COUNT(c) > 0 THEN TRUE ELSE FALSE END FROM CropCycle c " +
            "WHERE c.crop.id = :cropId AND c.deletedAt IS NULL")
    boolean existsByCropId(@Param("cropId") UUID cropId);
}