package com.agriva.poultry.events;

import com.agriva.poultry.repository.PoultryHouseRepository;
import com.agriva.shared.events.FarmDeletedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "agriva.poultry.enabled", havingValue = "true", matchIfMissing = true)
public class PoultryFarmDeletedListener {

    private final PoultryHouseRepository houseRepository;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onFarmDeleted(FarmDeletedEvent event) {
        if (event == null || event.farmId() == null) return;
        try {
            int count = houseRepository.softDeleteByFarmId(event.farmId(), LocalDateTime.now());
            log.info("Soft-deleted {} poultry house(s) for farm {} (cascade from farm deletion)",
                    count, event.farmId());
        } catch (RuntimeException ex) {
            log.error("Failed to cascade farm deletion to poultry houses for farm {}: {}",
                    event.farmId(), ex.getMessage(), ex);
        }
    }
}