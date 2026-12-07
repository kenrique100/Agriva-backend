package com.agriva.fishery.repository;

import com.agriva.fishery.model.entity.WaterThreshold;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface WaterThresholdRepository extends JpaRepository<WaterThreshold, UUID> {
    @Query("SELECT t FROM WaterThreshold t WHERE (t.farmId = :farmId OR t.farmId IS NULL) " +
            "AND t.species = :species AND t.stage IN (:stage, 'ALL')")
    List<WaterThreshold> findApplicable(@Param("farmId") UUID farmId,
                                        @Param("species") String species,
                                        @Param("stage") String stage);
}