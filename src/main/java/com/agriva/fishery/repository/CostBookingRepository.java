package com.agriva.fishery.repository;

import com.agriva.fishery.model.entity.CostBooking;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CostBookingRepository extends JpaRepository<CostBooking, UUID> {
    Optional<CostBooking> findByFarmIdAndSourceTypeAndSourceId(UUID farmId, String sourceType, UUID sourceId);
    List<CostBooking> findByFarmIdAndStatus(UUID farmId, CostBooking.CostBookingStatus status);
    List<CostBooking> findAllByFarmId(UUID farmId);
}