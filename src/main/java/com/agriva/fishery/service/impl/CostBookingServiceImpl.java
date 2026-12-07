package com.agriva.fishery.service.impl;

import com.agriva.finance.api.FinancePostingPort;
import com.agriva.fishery.model.entity.CostBooking;
import com.agriva.fishery.repository.CostBookingRepository;
import com.agriva.fishery.service.CostBookingService;
import com.agriva.shared.models.enums.Currency;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class CostBookingServiceImpl implements CostBookingService {

    private final CostBookingRepository repository;
    private final FinancePostingPort financePort;

    @Override
    @Transactional
    public void createOrUpdate(UUID farmId, UUID pondId, String sourceType, UUID sourceId, BigDecimal amount, Currency currency) {
        var existing = repository.findByFarmIdAndSourceTypeAndSourceId(farmId, sourceType, sourceId);
        if (existing.isPresent()) return;

        CostBooking booking = CostBooking.builder()
                .farmId(farmId).pondId(pondId).sourceType(sourceType).sourceId(sourceId)
                .amount(amount).currency(currency).status(CostBooking.CostBookingStatus.UNBOOKED)
                .build();
        repository.save(booking);
    }

    @Override
    @Transactional
    public void attemptBooking(UUID bookingId, UUID userId) {
        CostBooking booking = repository.findById(bookingId).orElseThrow();
        if (booking.getStatus() == CostBooking.CostBookingStatus.BOOKED) return;

        try {
            var cmd = new FinancePostingPort.ExpenseCommand(
                    booking.getFarmId(), userId, booking.getPondId(), "Cost booking: " + booking.getSourceType(),
                    booking.getAmount(), booking.getAmount(), booking.getCurrency(),
                    booking.getSourceType(), booking.getSourceId(), "System", LocalDate.now()
            );
            var result = financePort.postExpense(cmd);
            if (result.status() == FinancePostingPort.PostingResult.Status.BOOKED) {
                booking.setStatus(CostBooking.CostBookingStatus.BOOKED);
                booking.setLinkedExpenseId(result.id());
                booking.setErrorMessage(null);
            } else {
                booking.setStatus(CostBooking.CostBookingStatus.FAILED);
                booking.setErrorMessage("Finance refused: " + result.status());
            }
        } catch (Exception e) {
            booking.setStatus(CostBooking.CostBookingStatus.FAILED);
            booking.setErrorMessage(e.getMessage());
        }
        repository.save(booking);
    }

    @Override
    @Transactional
    public void bookAll(UUID farmId, UUID userId) {
        List<CostBooking> unbooked = getBookings(farmId, "UNBOOKED");
        for (CostBooking b : unbooked) {
            attemptBooking(b.getId(), userId);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<CostBooking> getBookings(UUID farmId, String status) {
        if (status != null && !status.isBlank()) {
            return repository.findByFarmIdAndStatus(farmId, CostBooking.CostBookingStatus.valueOf(status.toUpperCase()));
        }
        return repository.findAllByFarmId(farmId);
    }

    @Override
    @Transactional(readOnly = true)
    public CostBooking findBySource(UUID farmId, String sourceType, UUID sourceId) {
        return repository.findByFarmIdAndSourceTypeAndSourceId(farmId, sourceType, sourceId).orElse(null);
    }
}