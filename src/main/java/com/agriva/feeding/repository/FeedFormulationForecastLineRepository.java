package com.agriva.feeding.repository;

import com.agriva.feeding.model.entity.FeedFormulationForecastLine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface FeedFormulationForecastLineRepository
        extends JpaRepository<FeedFormulationForecastLine, UUID> {

    List<FeedFormulationForecastLine> findByForecastIdOrderByInclusionPercentDesc(UUID forecastId);
}