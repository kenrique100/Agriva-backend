package com.agriva.farming.repository;

import com.agriva.farming.model.entity.Harvest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface HarvestRepository extends JpaRepository<Harvest, UUID> {

    List<Harvest> findByCropCycleId(UUID cropCycleId);

    boolean existsByCropCycleId(UUID cropCycleId);
}