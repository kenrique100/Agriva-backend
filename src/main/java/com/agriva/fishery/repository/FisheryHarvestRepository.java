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
            "AND h.pondId = :pondId " +
            "AND h.harvestedAt >= :from AND h.harvestedAt <= :to " +
            "ORDER BY h.harvestedAt DESC, h.createdAt DESC")
    Page<Harvest> findByFarmAndPondInRange(
            @Param("farmId") UUID farmId,
            @Param("pondId") UUID pondId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to,
            Pageable pageable);

    @Query("SELECT h FROM FisheryHarvest h WHERE h.farmId = :farmId " +
            "AND h.pondId = :pondId " +
            "AND h.harvestedAt >= :from " +
            "ORDER BY h.harvestedAt DESC, h.createdAt DESC")
    Page<Harvest> findByFarmAndPondFrom(
            @Param("farmId") UUID farmId,
            @Param("pondId") UUID pondId,
            @Param("from") LocalDate from,
            Pageable pageable);

    @Query("SELECT h FROM FisheryHarvest h WHERE h.farmId = :farmId " +
            "AND h.pondId = :pondId " +
            "AND h.harvestedAt <= :to " +
            "ORDER BY h.harvestedAt DESC, h.createdAt DESC")
    Page<Harvest> findByFarmAndPondTo(
            @Param("farmId") UUID farmId,
            @Param("pondId") UUID pondId,
            @Param("to") LocalDate to,
            Pageable pageable);

    @Query("SELECT h FROM FisheryHarvest h WHERE h.farmId = :farmId " +
            "AND h.pondId = :pondId " +
            "ORDER BY h.harvestedAt DESC, h.createdAt DESC")
    Page<Harvest> findByFarmAndPond(
            @Param("farmId") UUID farmId,
            @Param("pondId") UUID pondId,
            Pageable pageable);

    @Query("SELECT h FROM FisheryHarvest h WHERE h.farmId = :farmId " +
            "AND h.harvestedAt >= :from AND h.harvestedAt <= :to " +
            "ORDER BY h.harvestedAt DESC, h.createdAt DESC")
    Page<Harvest> findByFarmInRange(
            @Param("farmId") UUID farmId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to,
            Pageable pageable);

    @Query("SELECT h FROM FisheryHarvest h WHERE h.farmId = :farmId " +
            "AND h.harvestedAt >= :from " +
            "ORDER BY h.harvestedAt DESC, h.createdAt DESC")
    Page<Harvest> findByFarmFrom(
            @Param("farmId") UUID farmId,
            @Param("from") LocalDate from,
            Pageable pageable);

    @Query("SELECT h FROM FisheryHarvest h WHERE h.farmId = :farmId " +
            "AND h.harvestedAt <= :to " +
            "ORDER BY h.harvestedAt DESC, h.createdAt DESC")
    Page<Harvest> findByFarmTo(
            @Param("farmId") UUID farmId,
            @Param("to") LocalDate to,
            Pageable pageable);

    default Page<Harvest> findByFarmWithFilters(UUID farmId,
                                                UUID pondId,
                                                LocalDate from,
                                                LocalDate to,
                                                Pageable pageable) {
        if (pondId != null) {
            if (from != null && to != null) return findByFarmAndPondInRange(farmId, pondId, from, to, pageable);
            if (from != null)                return findByFarmAndPondFrom(farmId, pondId, from, pageable);
            if (to != null)                  return findByFarmAndPondTo(farmId, pondId, to, pageable);
            return findByFarmAndPond(farmId, pondId, pageable);
        }
        if (from != null && to != null) return findByFarmInRange(farmId, from, to, pageable);
        if (from != null)                return findByFarmFrom(farmId, from, pageable);
        if (to != null)                  return findByFarmTo(farmId, to, pageable);
        return findByFarmId(farmId, pageable);
    }
}