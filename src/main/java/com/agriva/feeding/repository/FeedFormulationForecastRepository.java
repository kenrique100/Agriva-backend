package com.agriva.feeding.repository;

import com.agriva.feeding.model.entity.FeedFormulationForecast;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface FeedFormulationForecastRepository
        extends JpaRepository<FeedFormulationForecast, UUID> {

    @Query("SELECT f FROM FeedFormulationForecast f " +
            "WHERE f.farmId = :farmId AND f.deletedAt IS NULL " +
            "ORDER BY f.createdAt DESC")
    Page<FeedFormulationForecast> findByFarmIdLive(@Param("farmId") UUID farmId,
                                                   Pageable pageable);

    @Query("SELECT f FROM FeedFormulationForecast f " +
            "WHERE f.id = :id AND f.farmId = :farmId AND f.deletedAt IS NULL")
    Optional<FeedFormulationForecast> findByIdAndFarmIdLive(@Param("id") UUID id,
                                                            @Param("farmId") UUID farmId);
}