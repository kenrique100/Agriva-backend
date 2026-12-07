package com.agriva.fishery.repository;

import com.agriva.fishery.model.entity.HarvestPayment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.UUID;

@Repository
public interface HarvestPaymentRepository extends JpaRepository<HarvestPayment, UUID> {

    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM HarvestPayment p WHERE p.harvestId = :harvestId")
    BigDecimal sumAmountByHarvestId(@Param("harvestId") UUID harvestId);
}