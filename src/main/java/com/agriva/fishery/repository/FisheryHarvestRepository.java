package com.agriva.fishery.repository;

import com.agriva.fishery.model.entity.Harvest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Repository
public interface FisheryHarvestRepository extends JpaRepository<Harvest, UUID> {

    @Query("SELECT h FROM FisheryHarvest h WHERE h.pondId = :pondId " +
            "ORDER BY h.harvestedAt DESC, h.createdAt DESC")
    Page<Harvest> findByPondId(@Param("pondId") UUID pondId, Pageable pageable);

    @Query("SELECT h FROM FisheryHarvest h WHERE h.farmId = :farmId " +
            "ORDER BY h.harvestedAt DESC, h.createdAt DESC")
    Page<Harvest> findByFarmId(@Param("farmId") UUID farmId, Pageable pageable);

    @Query("SELECT COALESCE(SUM(h.totalWeightKg), 0) FROM FisheryHarvest h " +
            "WHERE h.pondId = :pondId AND h.harvestedAt BETWEEN :from AND :to " +
            "AND h.totalWeightKg IS NOT NULL")
    BigDecimal sumTotalWeightKgInRange(
            @Param("pondId") UUID pondId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to);

    @Query("SELECT h FROM FisheryHarvest h WHERE h.farmId = :farmId " +
            "AND (:pondId IS NULL OR h.pondId = :pondId) " +
            "AND (:from IS NULL OR h.harvestedAt >= :from) " +
            "AND (:to IS NULL OR h.harvestedAt <= :to)")
    Page<Harvest> findByFarmWithFilters(
            @Param("farmId") UUID farmId,
            @Param("pondId") UUID pondId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to,
            Pageable pageable);
}