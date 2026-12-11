package com.agriva.finance.utils;

import com.agriva.finance.repository.TransactionRepository;
import com.agriva.shared.exception.ResourceNotFoundException;
import com.agriva.shared.port.PondLookupPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class FinanceFarmValidator {

    private final TransactionRepository transactionRepository;
    private final PondLookupPort pondLookupPort;

    public void validateTransactionBelongsToFarm(UUID transactionId, UUID farmId) {
        if (transactionId == null) return;
        transactionRepository.findByIdAndFarmIdLive(transactionId, farmId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Transaction " + transactionId + " does not belong to farm " + farmId));
    }

    public void validatePondBelongsToFarm(UUID pondId, UUID farmId) {
        if (pondId == null) return;
        if (!pondLookupPort.belongsToFarm(farmId, pondId)) {
            throw new ResourceNotFoundException(
                    "Pond " + pondId + " does not belong to farm " + farmId);
        }
    }

    public void validateSourcePair(String sourceType, UUID sourceId) {
        boolean typePresent = sourceType != null && !sourceType.isBlank();
        boolean idPresent = sourceId != null;
        if (typePresent != idPresent) {
            throw new IllegalArgumentException(
                    "sourceType and sourceId must be provided together");
        }
    }
}