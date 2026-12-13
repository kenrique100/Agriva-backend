package com.agriva.feeding.repository;

import com.agriva.feeding.model.entity.FeedStoreMovement;
import com.agriva.feeding.model.enums.FeedStoreMovementType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface FeedStoreMovementRepository
        extends JpaRepository<FeedStoreMovement, UUID> {

    Page<FeedStoreMovement> findByFarmIdOrderByPerformedAtDesc(UUID farmId, Pageable pageable);

    List<FeedStoreMovement> findByFarmIdAndFeedBatchIdOrderByPerformedAtDesc(
            UUID farmId, UUID feedBatchId);

    List<FeedStoreMovement> findByFarmIdAndMovementTypeOrderByPerformedAtDesc(
            UUID farmId, FeedStoreMovementType type);
}