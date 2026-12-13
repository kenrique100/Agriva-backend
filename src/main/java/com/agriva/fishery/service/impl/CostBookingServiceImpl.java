package com.agriva.fishery.service.impl;

import com.agriva.finance.api.FinancePostingPort;
import com.agriva.fishery.model.entity.CostBooking;
import com.agriva.fishery.repository.CostBookingRepository;
import com.agriva.fishery.service.CostBookingService;
import com.agriva.fishery.util.FisheryTextUtils;
import com.agriva.shared.models.enums.Currency;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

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
    private final TransactionTemplate txTemplate;

    @Override
    @Transactional
    public void createOrUpdate(UUID farmId, UUID pondId, String sourceType, UUID sourceId,
                               BigDecimal amount, Currency currency) {
        var existing = repository.findByFarmIdAndSourceTypeAndSourceId(farmId, sourceType, sourceId);
        if (existing.isPresent()) return;

        CostBooking booking = CostBooking.builder()
                .farmId(farmId).pondId(pondId)
                .sourceType(sourceType).sourceId(sourceId)
                .amount(amount).currency(currency)
                .status(CostBooking.CostBookingStatus.UNBOOKED)
                .build();
        repository.save(booking);
    }

    @Override
    public void attemptBooking(UUID bookingId, UUID userId) {
        CostBooking booking = txTemplate.execute(s -> {
            CostBooking b = repository.findById(bookingId).orElse(null);
            if (b == null) return null;
            if (b.getStatus() == CostBooking.CostBookingStatus.BOOKED) return null;
            return b;
        });
        if (booking == null) return;

        FinancePostingPort.PostingResult result = null;
        String errorMessage = null;
        try {
            var cmd = new FinancePostingPort.ExpenseCommand(
                    booking.getFarmId(), userId, booking.getPondId(),
                    "Cost booking: " + booking.getSourceType(),
                    booking.getAmount(), booking.getAmount(), booking.getCurrency(),
                    booking.getSourceType(), booking.getSourceId(),
                    "System", LocalDate.now()
            );
            result = financePort.postExpense(cmd);
        } catch (Exception e) {
            errorMessage = e.getMessage();
            log.warn("Finance postExpense failed for booking {}: {}", bookingId, e.getMessage());
        }

        final FinancePostingPort.PostingResult finalResult = result;
        final String finalError = errorMessage;
        txTemplate.execute(s -> {
            CostBooking b = repository.findById(bookingId).orElseThrow();
            if (finalResult != null) {
                boolean success =
                        finalResult.status() == FinancePostingPort.PostingResult.Status.BOOKED
                                || finalResult.status() == FinancePostingPort.PostingResult.Status.ALREADY_BOOKED;
                if (success) {
                    b.setStatus(CostBooking.CostBookingStatus.BOOKED);
                    if (finalResult.id() != null) {
                        b.setLinkedExpenseId(finalResult.id());
                    }
                    b.setErrorMessage(null);
                } else {
                    b.setStatus(CostBooking.CostBookingStatus.FAILED);
                    b.setErrorMessage("Finance refused: " + finalResult.status());
                }
            } else {
                b.setStatus(CostBooking.CostBookingStatus.FAILED);
                b.setErrorMessage(FisheryTextUtils.truncate(finalError, 255));
            }
            repository.save(b);
            return null;
        });
    }

    @Override
    public void bookAll(UUID farmId, UUID userId) {
        List<CostBooking> unbooked = getBookings(farmId, "UNBOOKED");
        for (CostBooking b : unbooked) {
            try {
                attemptBooking(b.getId(), userId);
            } catch (Exception e) {
                log.warn("Failed to process booking {}: {}", b.getId(), e.getMessage());
            }
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<CostBooking> getBookings(UUID farmId, String status) {
        if (status != null && !status.isBlank()) {
            return repository.findByFarmIdAndStatus(
                    farmId, CostBooking.CostBookingStatus.valueOf(status.toUpperCase()));
        }
        return repository.findAllByFarmId(farmId);
    }

    @Override
    @Transactional(readOnly = true)
    public CostBooking findBySource(UUID farmId, String sourceType, UUID sourceId) {
        return repository.findByFarmIdAndSourceTypeAndSourceId(farmId, sourceType, sourceId)
                .orElse(null);
    }
}