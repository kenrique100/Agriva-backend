package com.agriva.fishery.repository;

import com.agriva.fishery.model.entity.GrowthSample;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface GrowthSampleRepository extends JpaRepository<GrowthSample, UUID> {

    @Query("SELECT g FROM GrowthSample g WHERE g.pondId = :pondId")
    Page<GrowthSample> findByPondId(@Param("pondId") UUID pondId, Pageable pageable);

    @Query("SELECT g FROM GrowthSample g WHERE g.farmId = :farmId")
    Page<GrowthSample> findByFarmId(@Param("farmId") UUID farmId, Pageable pageable);

    @Query("SELECT g FROM GrowthSample g WHERE g.pondId = :pondId " +
            "ORDER BY g.sampledAt DESC, g.createdAt DESC")
    List<GrowthSample> findLatestByPondId(@Param("pondId") UUID pondId, Pageable pageable);

    @Query("SELECT g FROM GrowthSample g WHERE g.pondId = :pondId AND g.species = :species " +
            "ORDER BY g.sampledAt DESC, g.createdAt DESC")
    List<GrowthSample> findLatestByPondIdAndSpecies(
            @Param("pondId") UUID pondId,
            @Param("species") String species,
            Pageable pageable);

    default Optional<GrowthSample> findTopByPondIdOrderBySampledAtDesc(UUID pondId) {
        return findLatestByPondId(pondId, Pageable.ofSize(1)).stream().findFirst();
    }

    @Query("SELECT MAX(g.sampledAt) FROM GrowthSample g " +
            "WHERE g.pondId = :pondId AND LOWER(g.species) = LOWER(:species)")
    Optional<LocalDate> findLatestSampleDate(
            @Param("pondId") UUID pondId,
            @Param("species") String species);

    @Query("SELECT g.averageWeightG FROM GrowthSample g " +
            "WHERE g.pondId = :pondId AND LOWER(g.species) = LOWER(:species) " +
            "AND g.sampledAt <= :date " +
            "ORDER BY g.sampledAt DESC, g.createdAt DESC")
    List<BigDecimal> findAverageWeightAtOrBefore(
            @Param("pondId") UUID pondId,
            @Param("species") String species,
            @Param("date") LocalDate date,
            Pageable pageable);

    default Optional<BigDecimal> findLatestAverageWeightAtOrBefore(
            UUID pondId, String species, LocalDate date) {
        return findAverageWeightAtOrBefore(pondId, species, date, Pageable.ofSize(1))
                .stream().findFirst();
    }

    @Query("SELECT g FROM GrowthSample g WHERE g.pondId IN :pondIds " +
            "AND NOT EXISTS (SELECT g2 FROM GrowthSample g2 WHERE g2.pondId = g.pondId " +
            "AND (g2.sampledAt > g.sampledAt " +
            "OR (g2.sampledAt = g.sampledAt AND g2.createdAt > g.createdAt)))")
    List<GrowthSample> findLatestPerPondIn(@Param("pondIds") List<UUID> pondIds);

    @Query("SELECT g FROM GrowthSample g WHERE g.farmId = :farmId " +
            "AND (:pondId IS NULL OR g.pondId = :pondId) " +
            "AND (:from IS NULL OR g.sampledAt >= :from) " +
            "AND (:to IS NULL OR g.sampledAt <= :to)")
    Page<GrowthSample> findByFarmWithFilters(
            @Param("farmId") UUID farmId,
            @Param("pondId") UUID pondId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to,
            Pageable pageable);
}