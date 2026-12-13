package com.agriva.task.utils;

import com.agriva.personnel.models.entity.Personnel;
import com.agriva.personnel.repository.PersonnelRepository;
import com.agriva.task.model.dto.response.ProductivityStatsResponse;
import com.agriva.task.model.entity.Task;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class TaskProductivityHelper {

    private final PersonnelRepository personnelRepository;

    public void rollProductivity(Personnel p, Double hours) {
        if (hours == null || hours <= 0) return;
        LocalDate today = LocalDate.now();
        if (!today.equals(p.getLastProductivityUpdate())) {
            int days = p.getWorkingDaysCount() == null ? 0 : p.getWorkingDaysCount();
            p.setWorkingDaysCount(days + 1);
            p.setLastProductivityUpdate(today);
        }
        p.setTotalHoursWorkedLast30Days(
                (p.getTotalHoursWorkedLast30Days() == null ? 0.0 : p.getTotalHoursWorkedLast30Days()) + hours);
        personnelRepository.save(p);
    }

    public ProductivityStatsResponse buildStats(Personnel p, List<Task> validatedTasks) {
        double hours = validatedTasks.stream()
                .mapToDouble(t -> t.getActualHours() != null ? t.getActualHours() : 0.0)
                .sum();
        int days = p.getWorkingDaysCount() == null ? 0 : p.getWorkingDaysCount();
        double dailyAvg = days > 0 ? hours / days : 0.0;
        double expectedHours = validatedTasks.stream()
                .mapToDouble(t -> t.getExpectedHours() != null ? t.getExpectedHours() : 0)
                .sum();
        double pct = expectedHours > 0 ? (hours / expectedHours) * 100.0 : 0.0;
        LocalDate periodStart = p.getCurrentPeriodStartDate() != null
                ? p.getCurrentPeriodStartDate() : LocalDate.now();

        return ProductivityStatsResponse.builder()
                .totalHoursWorked(hours)
                .dailyAverage(dailyAvg)
                .workingDays(days)
                .periodStartDate(periodStart)
                .periodEndDate(LocalDate.now())
                .productivityPercentage(pct)
                .build();
    }

    public ProductivitySnapshot snapshot(List<Task> validatedTasks) {
        double hours = 0.0;
        Set<LocalDate> days = new HashSet<>();
        for (Task t : validatedTasks) {
            if (t.getValidationTime() == null) continue;
            hours += (t.getActualHours() != null ? t.getActualHours() : 0.0);
            days.add(t.getValidationTime().toLocalDate());
        }
        return new ProductivitySnapshot(hours, days.size());
    }

    public boolean applyAndSave(Personnel p, ProductivitySnapshot snap) {
        boolean changed = false;
        if (p.getTotalHoursWorkedLast30Days() == null
                || Math.abs(p.getTotalHoursWorkedLast30Days() - snap.hours()) > 0.001) {
            p.setTotalHoursWorkedLast30Days(snap.hours());
            changed = true;
        }
        if (p.getTotalProductiveDays() == null || p.getTotalProductiveDays() != snap.days()) {
            p.setTotalProductiveDays(snap.days());
            changed = true;
        }
        if (changed) {
            p.setLastProductivityUpdate(LocalDate.now());
            personnelRepository.save(p);
        }
        return changed;
    }

    public record ProductivitySnapshot(double hours, int days) {}
}