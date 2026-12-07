package com.agriva.fishery.repository;

import com.agriva.fishery.model.entity.PondStockMovement;
import com.agriva.fishery.model.enums.StockMovementType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Repository
public interface PondStockMovementRepository extends JpaRepository<PondStockMovement, UUID> {

    @Query("SELECT m FROM PondStockMovement m " +
            "WHERE m.pondId = :pondId AND LOWER(m.species) = LOWER(:species) " +
            "ORDER BY m.occurredOn ASC, m.createdAt ASC")
    List<PondStockMovement> findAllByPondAndSpecies(
            @Param("pondId") UUID pondId,
            @Param("species") String species);

    @Query("SELECT COALESCE(SUM(m.quantityDelta), 0) FROM PondStockMovement m " +
            "WHERE m.pondId = :pondId AND LOWER(m.species) = LOWER(:species) " +
            "AND m.occurredOn > :date")
    long sumQuantityDeltaAfter(
            @Param("pondId") UUID pondId,
            @Param("species") String species,
            @Param("date") LocalDate date);

    @Query("SELECT m FROM PondStockMovement m WHERE m.pondId = :pondId " +
            "AND (:from IS NULL OR m.occurredOn >= :from) " +
            "AND (:to IS NULL OR m.occurredOn <= :to) " +
            "AND (:type IS NULL OR m.movementType = :type) " +
            "ORDER BY m.occurredOn DESC, m.createdAt DESC")
    Page<PondStockMovement> findMovements(
            @Param("pondId") UUID pondId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to,
            @Param("type") StockMovementType type,
            Pageable pageable);
}