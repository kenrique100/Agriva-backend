package com.agriva.fishery.repository;

import com.agriva.fishery.model.entity.PondStock;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PondStockRepository extends JpaRepository<PondStock, UUID> {

    @Query("SELECT s FROM PondStock s JOIN Pond p ON s.pondId = p.id " +
            "WHERE s.pondId = :pondId AND p.deletedAt IS NULL")
    List<PondStock> findByPondId(@Param("pondId") UUID pondId);

    @Query("SELECT s FROM PondStock s JOIN Pond p ON s.pondId = p.id " +
            "WHERE s.pondId IN :pondIds AND p.deletedAt IS NULL")
    List<PondStock> findByPondIdIn(@Param("pondIds") List<UUID> pondIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM PondStock s " +
            "WHERE s.pondId = :pondId AND LOWER(s.species) = LOWER(:species)")
    Optional<PondStock> findByPondIdAndSpeciesForUpdate(
            @Param("pondId") UUID pondId,
            @Param("species") String species);

    @Query("SELECT s FROM PondStock s " +
            "WHERE s.pondId = :pondId AND LOWER(s.species) = LOWER(:species)")
    Optional<PondStock> findByPondIdAndSpecies(
            @Param("pondId") UUID pondId,
            @Param("species") String species);

    @Query("SELECT CASE WHEN SUM(s.quantity) > 0 THEN " +
            "       SUM(s.averageWeightG * s.quantity) / SUM(s.quantity) " +
            "       ELSE NULL END " +
            "FROM PondStock s JOIN Pond p ON s.pondId = p.id " +
            "WHERE p.farmId = :farmId AND p.deletedAt IS NULL " +
            "AND s.averageWeightG IS NOT NULL AND s.quantity > 0")
    BigDecimal calculateFarmAverageWeight(@Param("farmId") UUID farmId);
}