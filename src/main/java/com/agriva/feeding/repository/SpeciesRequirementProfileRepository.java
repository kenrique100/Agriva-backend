package com.agriva.feeding.repository;

import com.agriva.feeding.model.entity.SpeciesRequirementProfile;
import com.agriva.feeding.port.ConsumerType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Repository
public interface SpeciesRequirementProfileRepository
        extends JpaRepository<SpeciesRequirementProfile, UUID> {

    @Query("SELECT p FROM SpeciesRequirementProfile p " +
            "WHERE p.consumerType = :consumerType " +
            "AND LOWER(p.speciesCode) = LOWER(:species) " +
            "AND (p.productionType IS NULL OR p.productionType = :productionType) " +
            "AND (p.growthStage IS NULL OR p.growthStage = :growthStage) " +
            "AND (p.effectiveFrom IS NULL OR p.effectiveFrom <= :asOf) " +
            "AND (p.effectiveTo IS NULL OR p.effectiveTo > :asOf) " +
            "ORDER BY p.productionType NULLS LAST, p.growthStage NULLS LAST")
    List<SpeciesRequirementProfile> findApplicable(
            @Param("consumerType") ConsumerType consumerType,
            @Param("species") String species,
            @Param("productionType") String productionType,
            @Param("growthStage") String growthStage,
            @Param("asOf") LocalDate asOf);
}