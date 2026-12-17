package com.agriva.task.utils;

import com.agriva.identity.models.entity.User;
import com.agriva.identity.repository.AuthRepository;
import com.agriva.personnel.models.entity.Personnel;
import com.agriva.personnel.repository.PersonnelRepository;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.PersonnelAccessDeniedException;
import com.agriva.shared.exception.PersonnelNotFoundException;
import com.agriva.shared.exception.TaskNotFoundException;
import com.agriva.shared.security.RoleConstants;
import com.agriva.task.model.entity.Task;
import com.agriva.task.model.enums.TaskStatus;
import com.agriva.task.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class TaskHelper {

    private static final String ONE_OPEN_INDEX = "ux_tasks_one_open_per_personnel";

    private final TaskRepository taskRepository;
    private final PersonnelRepository personnelRepository;
    private final AuthRepository authRepository;

    public Task load(UUID id, UUID farmId) {
        return taskRepository.findByIdAndFarmIdLive(id, farmId)
                .orElseThrow(() -> new TaskNotFoundException("Task not found with ID: " + id));
    }

    public Personnel loadPersonnel(UUID personnelId, UUID farmId) {
        return personnelRepository.findByIdAndFarmIdLive(personnelId, farmId)
                .orElseThrow(() -> new PersonnelNotFoundException(
                        "Personnel not found: " + personnelId));
    }

    public Optional<Personnel> findTaskPersonnel(Task t, UUID farmId) {
        return personnelRepository.findByIdAndFarmIdLive(t.getPersonnelId(), farmId);
    }

    public void assertActorOwnsTask(Task t, UUID actorUserId, UUID farmId) {
        Personnel own = personnelRepository.findByIdAndFarmIdLive(t.getPersonnelId(), farmId)
                .orElseThrow(() -> new PersonnelAccessDeniedException("Personnel not found"));
        if (own.getUserId() == null || !actorUserId.equals(own.getUserId())) {
            throw new PersonnelAccessDeniedException("You can only act on your own tasks");
        }
    }

    public boolean isAdminPersonnel(Personnel p) {
        if (p == null || p.getUserId() == null) return false;
        return authRepository.findById(p.getUserId())
                .map(u -> RoleConstants.ADMIN.equals(u.getRole()))
                .orElse(false);
    }

    public List<Personnel> loadAllActiveStaff() {
        return personnelRepository.findAll().stream()
                .filter(p -> p.getDeletedAt() == null)
                .filter(p -> !Boolean.TRUE.equals(p.getIsFarmOwner()))
                .filter(p -> !isAdminPersonnel(p))
                .toList();
    }

    public int bulkResetProductivity() {
        return personnelRepository.bulkResetProductivity(LocalDate.now());
    }

    public TaskStatus parseStatus(String status) {
        if (status == null || status.isBlank()) return null;
        try {
            return TaskStatus.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BusinessException("Invalid status filter: " + status);
        }
    }

    public boolean isOneOpenTaskViolation(DataIntegrityViolationException e) {
        Throwable cause = e.getMostSpecificCause();
        String msg = cause != null ? cause.getMessage() : null;
        return msg != null && msg.contains(ONE_OPEN_INDEX);
    }

    public Map<UUID, String> resolvePersonnelNames(List<Task> tasks, UUID farmId) {
        List<UUID> ids = tasks.stream()
                .map(Task::getPersonnelId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (ids.isEmpty()) return Map.of();
        return personnelRepository.findAllById(ids).stream()
                .filter(p -> farmId.equals(p.getFarmId()))
                .filter(p -> p.getDeletedAt() == null)
                .collect(Collectors.toMap(
                        Personnel::getId,
                        p -> p.getName() != null ? p.getName() : "Unknown",
                        (a, b) -> a));
    }
}