package com.agriva.finance.scheduler;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class IncomeStagingScheduler {

    private final IncomeStagedProcessor processor;

    @Scheduled(cron = "${agriva.income.validator.cron:0 * * * * *}")
    public void process() {
        processor.process();
    }
}