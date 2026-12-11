package com.agriva.finance.scheduler;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ExpenseStagingScheduler {

    private final ExpenseStagedProcessor processor;

    @Scheduled(cron = "${agriva.expense.validator.cron:0 * * * * *}")
    public void process() {
        processor.process();
    }
}