package com.agriva.task.utils;

import com.agriva.task.model.entity.Task;
import com.agriva.task.model.enums.TaskStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;

@Slf4j
@Component
public class TaskTimeCalculator {

    public void accumulateSegment(Task t, LocalDateTime now) {
        LocalDateTime segmentStart = segmentStart(t);
        if (segmentStart == null) return;
        long minutes = Math.max(0, Duration.between(segmentStart, now).toMinutes());
        long total = (t.getTotalWorkedMinutes() == null ? 0L : t.getTotalWorkedMinutes()) + minutes;
        t.setTotalWorkedMinutes(total);
        t.setActualHours(total / 60.0);
    }

    public boolean autoStopOne(Task t, LocalDateTime now) {
        LocalDateTime segmentStart = segmentStart(t);
        if (segmentStart == null) {
            log.warn("Task {} is IN_PROGRESS but has no start/resume timestamp — skipping", t.getId());
            return false;
        }
        long expectedMinutes = (t.getExpectedHours() != null ? t.getExpectedHours() : 0) * 60L;
        long accumulated = t.getTotalWorkedMinutes() != null ? t.getTotalWorkedMinutes() : 0L;
        long remaining = expectedMinutes - accumulated;

        LocalDateTime stopAt;
        long segmentMinutes;

        if (remaining > 0) {
            LocalDateTime budgetDeadline = segmentStart.plusMinutes(remaining);
            stopAt = budgetDeadline.isAfter(now) ? now : budgetDeadline;
            segmentMinutes = Math.max(0, Duration.between(segmentStart, stopAt).toMinutes());
        } else {
            stopAt = now;
            segmentMinutes = Math.max(0, Duration.between(segmentStart, now).toMinutes());
        }

        long newTotal = accumulated + segmentMinutes;
        t.setTotalWorkedMinutes(newTotal);
        t.setActualHours(newTotal / 60.0);
        t.setStopTime(stopAt);
        t.setStatus(TaskStatus.SUBMITTED);
        t.setIsSubmitted(true);
        return true;
    }

    private static LocalDateTime segmentStart(Task t) {
        return t.getLastResumeTime() != null ? t.getLastResumeTime() : t.getStartTime();
    }
}