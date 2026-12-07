package com.agriva.fishery.service;

import com.agriva.fishery.model.entity.CostBooking;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface CostBookingService {
    void createOrUpdate(UUID farmId, UUID pondId, String sourceType, UUID sourceId, BigDecimal amount, com.agriva.shared.models.enums.Currency currency);
    void attemptBooking(UUID bookingId, UUID userId);
    void bookAll(UUID farmId, UUID userId);
    List<CostBooking> getBookings(UUID farmId, String status);
    CostBooking findBySource(UUID farmId, String sourceType, UUID sourceId);
}