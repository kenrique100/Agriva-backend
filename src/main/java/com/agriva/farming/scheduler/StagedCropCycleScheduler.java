package com.agriva.farming.scheduler;

import com.agriva.farming.services.StagedCropCycleProcessingService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class StagedCropCycleScheduler {

    private final StagedCropCycleProcessingService processingService;

    @Scheduled(cron = "${agriva.crop.validator.cron:0 * * * * *}")
    public void process() {
        processingService.process();
    }
}