package com.agriva.fishery.events;

import com.agriva.fishery.repository.PondRepository;
import com.agriva.shared.events.FarmDeletedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.LocalDateTime;

/**
 * Cascades farm soft-deletion to ponds.
 *
 * <p>Uses {@link TransactionalEventListener} with {@code AFTER_COMMIT} so the
 * UPDATE runs in a fresh transaction only after the farm-deletion transaction
 * has fully committed. Running it inside the farm-deletion transaction would
 * deadlock against the farm row lock (the pond UPDATE needs a shared FK lock
 * on {@code farms.id} that the outer transaction already holds).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class FarmDeletedListener {

    private final PondRepository pondRepository;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onFarmDeleted(FarmDeletedEvent event) {
        if (event == null || event.farmId() == null) return;
        try {
            int count = pondRepository.softDeleteByFarmId(event.farmId(), LocalDateTime.now());
            log.info("Soft-deleted {} pond(s) for farm {} (cascade from farm deletion)",
                    count, event.farmId());
        } catch (RuntimeException ex) {
            log.error("Failed to cascade farm deletion to ponds for farm {}: {}",
                    event.farmId(), ex.getMessage(), ex);
        }
    }
}