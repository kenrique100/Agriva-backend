package com.agriva.poultry.repository;

import com.agriva.poultry.model.entity.PoultryPopulationMovement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface PoultryPopulationMovementRepository
        extends JpaRepository<PoultryPopulationMovement, UUID> {
}