package com.agriva.poultry.repository;

import com.agriva.poultry.model.entity.PoultryMortalityRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface PoultryMortalityRecordRepository
        extends JpaRepository<PoultryMortalityRecord, UUID> {

    @Query("SELECT m FROM PoultryMortalityRecord m WHERE m.batchId = :batchId " +
            "ORDER BY m.recordedAt DESC, m.createdAt DESC")
    Page<PoultryMortalityRecord> findByBatchId(@Param("batchId") UUID batchId, Pageable pageable);
}