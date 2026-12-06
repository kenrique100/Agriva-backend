package com.agriva.feeding.repository;

import com.agriva.feeding.model.entity.FeedBatch;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface FeedBatchRepository extends JpaRepository<FeedBatch, UUID> {

    @Query("SELECT b FROM FeedBatch b WHERE b.farmId = :farmId")
    Page<FeedBatch> findByFarmId(@Param("farmId") UUID farmId, Pageable pageable);

    @Query("SELECT b FROM FeedBatch b WHERE b.id = :id AND b.farmId = :farmId")
    Optional<FeedBatch> findByIdAndFarmId(@Param("id") UUID id, @Param("farmId") UUID farmId);

    @Query("SELECT COUNT(b) FROM FeedBatch b " +
            "WHERE b.forecastId = :forecastId AND b.farmId = :farmId")
    long countByForecastIdAndFarmId(
            @Param("forecastId") UUID forecastId, @Param("farmId") UUID farmId);

    @Query("SELECT b FROM FeedBatch b " +
            "WHERE b.idempotencyKey = :key AND b.farmId = :farmId")
    Optional<FeedBatch> findByIdempotencyKeyAndFarmId(
            @Param("key") String idempotencyKey, @Param("farmId") UUID farmId);

    @Query("SELECT CASE WHEN SUM(b.producedKg) > 0 " +
            "THEN SUM(b.costTotal) / SUM(b.producedKg) ELSE NULL END " +
            "FROM FeedBatch b " +
            "WHERE b.farmId = :farmId " +
            "AND b.productionDate BETWEEN :from AND :to")
    BigDecimal averageCostPerKgInRange(
            @Param("farmId") UUID farmId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to);
}