package com.agriva.fishery.repository;

import com.agriva.fishery.model.entity.Treatment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TreatmentRepository extends JpaRepository<Treatment, UUID> {

    @Query("SELECT t FROM Treatment t WHERE t.farmId = :farmId")
    Page<Treatment> findByFarmId(@Param("farmId") UUID farmId, Pageable pageable);

    @Query("SELECT t FROM Treatment t WHERE t.pondId = :pondId")
    Page<Treatment> findByPondId(@Param("pondId") UUID pondId, Pageable pageable);

    @Query("SELECT t FROM Treatment t WHERE t.id = :id AND t.farmId = :farmId")
    Optional<Treatment> findByIdAndFarmId(@Param("id") UUID id, @Param("farmId") UUID farmId);

    @Query("SELECT t FROM Treatment t WHERE t.pondId = :pondId " +
            "AND t.voidedAt IS NULL " +
            "AND t.withdrawalDays IS NOT NULL AND t.withdrawalDays > 0")
    List<Treatment> findActiveWithdrawalCandidates(@Param("pondId") UUID pondId);

    @Query("SELECT t FROM Treatment t WHERE t.pondId IN :pondIds " +
            "AND t.voidedAt IS NULL " +
            "AND t.withdrawalDays IS NOT NULL AND t.withdrawalDays > 0")
    List<Treatment> findActiveWithdrawalCandidatesByPondIds(
            @Param("pondIds") List<UUID> pondIds);

    @Query("SELECT t FROM Treatment t WHERE t.pondId = :pondId AND t.voidedAt IS NULL " +
            "AND t.withdrawalDays IS NOT NULL AND t.withdrawalDays > 0 " +
            "AND LOWER(t.species) = LOWER(:species) " +
            "ORDER BY t.administeredAt DESC")
    List<Treatment> findActiveWithdrawalCandidatesForSpecies(
            @Param("pondId") UUID pondId,
            @Param("species") String species);

    @Query("SELECT t FROM Treatment t WHERE t.farmId = :farmId " +
            "AND (:pondId IS NULL OR t.pondId = :pondId) " +
            "AND (:from IS NULL OR t.administeredAt >= :from) " +
            "AND (:to IS NULL OR t.administeredAt <= :to)")
    Page<Treatment> findByFarmWithFilters(
            @Param("farmId") UUID farmId,
            @Param("pondId") UUID pondId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to,
            Pageable pageable);
}