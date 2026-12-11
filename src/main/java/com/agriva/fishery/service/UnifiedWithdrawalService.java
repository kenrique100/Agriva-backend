package com.agriva.fishery.service;

import com.agriva.fishery.repository.PondRepository;
import com.agriva.fishery.util.WithdrawalCalculator;
import com.agriva.shared.exception.PondNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UnifiedWithdrawalService {

    private final WithdrawalCalculator calculator;
    private final PondRepository pondRepository;

    @Transactional(readOnly = true)
    public LocalDate activeWithdrawalEndsOn(UUID farmId, UUID pondId, String species, LocalDate asOf) {
        pondRepository.findByIdAndFarmIdLive(pondId, farmId)
                .orElseThrow(() -> new PondNotFoundException("Pond not found: " + pondId));
        return calculator.earliestEndsOn(pondId, species, asOf);
    }

    @Transactional(readOnly = true)
    public List<WithdrawalSource> activeWithdrawals(UUID farmId, UUID pondId,
                                                    String species, LocalDate asOf) {
        pondRepository.findByIdAndFarmIdLive(pondId, farmId)
                .orElseThrow(() -> new PondNotFoundException("Pond not found: " + pondId));
        return calculator.activeWithdrawals(pondId, species, asOf).stream()
                .map(s -> new WithdrawalSource(s.type(), s.id(), s.endsOn()))
                .toList();
    }

    public record WithdrawalSource(String type, UUID id, LocalDate endsOn) {}
}