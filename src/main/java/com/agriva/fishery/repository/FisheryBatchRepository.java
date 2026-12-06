package com.agriva.fishery.repository;

import com.agriva.fishery.model.entity.FisheryBatch;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface FisheryBatchRepository extends JpaRepository<FisheryBatch, UUID> {

    @Query("SELECT b FROM FisheryBatch b WHERE b.farmId = :farmId " +
            "AND b.pondId = :pondId " +
            "ORDER BY b.startDate ASC, b.createdAt ASC")
    Page<FisheryBatch> findByPondId(@Param("farmId") UUID farmId,
                                    @Param("pondId") UUID pondId,
                                    Pageable pageable);

    @Query("SELECT b FROM FisheryBatch b WHERE b.farmId = :farmId " +
            "AND b.pondId = :pondId")
    List<FisheryBatch> findAllByPondId(@Param("farmId") UUID farmId,
                                       @Param("pondId") UUID pondId);

    @Query("SELECT b FROM FisheryBatch b WHERE b.id = :id AND b.farmId = :farmId")
    Optional<FisheryBatch> findByIdAndFarmId(@Param("id") UUID id,
                                             @Param("farmId") UUID farmId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM FisheryBatch b " +
            "WHERE b.farmId = :farmId AND b.pondId = :pondId " +
            "AND LOWER(b.species) = LOWER(:species) " +
            "AND b.status = 'ACTIVE' AND b.currentHeadCount > 0 " +
            "ORDER BY b.startDate ASC, b.createdAt ASC")
    List<FisheryBatch> findActiveForUpdateOrderedByStartDate(
            @Param("farmId") UUID farmId,
            @Param("pondId") UUID pondId,
            @Param("species") String species);

    default boolean existsByIdAndFarmId(UUID id, UUID farmId) {
        return findByIdAndFarmId(id, farmId).isPresent();
    }
}