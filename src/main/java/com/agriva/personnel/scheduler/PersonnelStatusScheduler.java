package com.agriva.personnel.scheduler;

import com.agriva.personnel.service.PersonnelService;
import com.agriva.shared.lock.DistributedLockService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
@Slf4j
public class PersonnelStatusScheduler {

    private final PersonnelService personnelService;
    private final DistributedLockService lock;

    @Scheduled(cron = "0 * * * * *")
    public void tick() {
        lock.runIfLocked("personnel-status-tick", Duration.ofSeconds(55), () -> {
            LocalDateTime now = LocalDateTime.now();
            personnelService.reactivateExpired(now);
            personnelService.purgeTerminated(now);
            return null;
        });
    }
}