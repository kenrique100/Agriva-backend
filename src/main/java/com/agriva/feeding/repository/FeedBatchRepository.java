package com.agriva.feeding.repository;

import com.agriva.feeding.model.entity.FeedBatch;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface FeedBatchRepository extends JpaRepository<FeedBatch, UUID> {

    @Query("SELECT b FROM FeedBatch b WHERE b.farmId = :farmId " +
            "ORDER BY b.productionDate DESC, b.createdAt DESC")
    Page<FeedBatch> findByFarmId(@Param("farmId") UUID farmId, Pageable pageable);

    @Query("SELECT b FROM FeedBatch b WHERE b.id = :id AND b.farmId = :farmId")
    Optional<FeedBatch> findByIdAndFarmId(@Param("id") UUID id, @Param("farmId") UUID farmId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM FeedBatch b WHERE b.id = :id AND b.farmId = :farmId")
    Optional<FeedBatch> findByIdAndFarmIdForUpdate(
            @Param("id") UUID id, @Param("farmId") UUID farmId);

    Optional<FeedBatch> findByIdempotencyKeyAndFarmId(String idempotencyKey, UUID farmId);

    long countByForecastIdAndFarmId(UUID forecastId, UUID farmId);

    @Query("SELECT b FROM FeedBatch b " +
            "WHERE b.farmId = :farmId " +
            "AND b.remainingQuantityKg > 0 " +
            "AND (b.expiryDate IS NULL OR b.expiryDate >= CURRENT_DATE) " +
            "AND b.qualityStatus = 'OK' " +
            "AND b.productionStatus = 'AVAILABLE' " +
            "ORDER BY b.expiryDate ASC NULLS LAST, b.productionDate ASC, b.createdAt ASC")
    List<FeedBatch> findAvailableFifo(@Param("farmId") UUID farmId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM FeedBatch b " +
            "WHERE b.farmId = :farmId " +
            "AND b.remainingQuantityKg > 0 " +
            "AND (b.expiryDate IS NULL OR b.expiryDate >= CURRENT_DATE) " +
            "AND b.qualityStatus = 'OK' " +
            "AND b.productionStatus = 'AVAILABLE' " +
            "ORDER BY b.expiryDate ASC NULLS LAST, b.productionDate ASC, b.createdAt ASC")
    List<FeedBatch> findAvailableFifoForUpdate(@Param("farmId") UUID farmId);

    @Query("SELECT b FROM FeedBatch b " +
            "WHERE b.farmId = :farmId " +
            "AND b.expiryDate IS NOT NULL AND b.expiryDate < CURRENT_DATE " +
            "AND b.remainingQuantityKg > 0")
    List<FeedBatch> findExpiredLots(@Param("farmId") UUID farmId);

    @Query("SELECT COALESCE(SUM(b.remainingQuantityKg), 0) FROM FeedBatch b " +
            "WHERE b.farmId = :farmId AND b.remainingQuantityKg > 0")
    BigDecimal sumRemainingByFarm(@Param("farmId") UUID farmId);

    @Query(value = """
            SELECT COALESCE(
                SUM(b.cost_total) / NULLIF(SUM(b.produced_kg), 0),
                0
            )
            FROM feed_batch b
            WHERE b.farm_id = :farmId
              AND b.production_date BETWEEN :from AND :to
              AND b.cost_total IS NOT NULL
            """, nativeQuery = true)
    BigDecimal averageCostPerKgInRange(
            @Param("farmId") UUID farmId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to);
}