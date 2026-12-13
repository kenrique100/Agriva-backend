package com.agriva.task.scheduler;

import com.agriva.task.service.TaskService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class TaskAutoStopScheduler {

    private final TaskService taskService;

    @Scheduled(cron = "0 * * * * *")
    public void autoStopOverdueTasks() {
        try {
            taskService.processTasksDueForAutoStop();
        } catch (Exception e) {
            log.error("Auto-stop sweep failed: {}", e.getMessage(), e);
        }
    }
}