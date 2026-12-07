package com.agriva.fishery.repository;

import com.agriva.fishery.model.entity.WaterReading;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface WaterReadingRepository extends JpaRepository<WaterReading, UUID> {

    @Query("SELECT r FROM WaterReading r WHERE r.pondId = :pondId AND r.voidedAt IS NULL " +
            "AND (:from IS NULL OR r.measuredAt >= :from) " +
            "AND (:to IS NULL OR r.measuredAt <= :to) " +
            "ORDER BY r.measuredAt DESC")
    Page<WaterReading> findForPond(@Param("pondId") UUID pondId,
                                   @Param("from") LocalDateTime from,
                                   @Param("to") LocalDateTime to,
                                   Pageable pageable);

    @Query("SELECT r FROM WaterReading r WHERE r.pondId = :pondId AND r.voidedAt IS NULL " +
            "ORDER BY r.measuredAt DESC")
    List<WaterReading> findLatestForPond(@Param("pondId") UUID pondId, Pageable pageable);

    @Query("SELECT r FROM WaterReading r WHERE r.id = :id AND r.farmId = :farmId")
    Optional<WaterReading> findByIdAndFarmId(@Param("id") UUID id, @Param("farmId") UUID farmId);
}