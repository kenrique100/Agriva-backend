package com.agriva.task.service.impl;

import com.agriva.personnel.models.entity.Personnel;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.PersonnelAccessDeniedException;
import com.agriva.task.kafka.producer.TaskProducer;
import com.agriva.task.mapper.TaskMapper;
import com.agriva.task.model.dto.requests.TaskCreateRequest;
import com.agriva.task.model.dto.requests.TaskSubmissionEvent;
import com.agriva.task.model.dto.requests.TaskUpdateRequest;
import com.agriva.task.model.dto.response.ProductivityStatsResponse;
import com.agriva.task.model.dto.response.StagedTaskResponse;
import com.agriva.task.model.dto.response.TaskBulkUploadResponse;
import com.agriva.task.model.dto.response.TaskResponse;
import com.agriva.task.model.entity.StagedTask;
import com.agriva.task.model.entity.Task;
import com.agriva.task.model.enums.StagedTaskStatus;
import com.agriva.task.model.enums.TaskStatus;
import com.agriva.task.repository.StagedTaskRepository;
import com.agriva.task.repository.TaskRepository;
import com.agriva.task.service.TaskAssignmentRules;
import com.agriva.task.service.TaskService;
import com.agriva.task.utils.TaskExcelParser;
import com.agriva.task.utils.TaskHelper;
import com.agriva.task.utils.TaskProductivityHelper;
import com.agriva.task.utils.TaskTimeCalculator;
import com.agriva.task.utils.TaskValidator;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class TaskServiceImpl implements TaskService {

    private final TaskRepository taskRepository;
    private final StagedTaskRepository stagedRepo;
    private final TaskValidator validator;
    private final TaskMapper mapper;
    private final TaskProducer taskProducer;
    private final TaskExcelParser excelParser;
    private final ObjectMapper objectMapper;
    private final TaskAssignmentRules assignmentRules;
    private final TaskHelper helper;
    private final TaskTimeCalculator timeCalculator;
    private final TaskProductivityHelper productivityHelper;

    @Override
    @Transactional
    public TaskResponse create(TaskCreateRequest req, UUID farmId, UUID assignedByUserId) {
        Personnel p = assignmentRules.validateAssignable(req.getPersonnelId(), farmId, null);
        if (helper.isAdminPersonnel(p)) {
            throw new BusinessException("Admin users cannot be assigned tasks.");
        }
        Task t = Task.builder()
                .farmId(farmId)
                .personnelId(p.getId())
                .pondId(req.getPondId())
                .title(req.getTitle())
                .description(req.getDescription())
                .deadline(req.getDeadline())
                .expectedHours(req.getExpectedHours())
                .status(TaskStatus.PENDING)
                .assignedByUserId(assignedByUserId)
                .build();
        try {
            return mapper.toResponse(taskRepository.saveAndFlush(t));
        } catch (DataIntegrityViolationException e) {
            if (helper.isOneOpenTaskViolation(e)) {
                throw new BusinessException(String.format(
                        "%s already has an open task. Finish or cancel it first.", p.getName()));
            }
            throw e;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TaskResponse> list(UUID farmId, UUID personnelId, String status, Pageable pageable) {
        TaskStatus statusEnum = helper.parseStatus(status);
        Page<Task> page;
        if (personnelId != null && statusEnum != null) {
            page = taskRepository.findByFarmIdAndPersonnelIdAndStatusLive(farmId, personnelId, statusEnum, pageable);
        } else if (personnelId != null) {
            page = taskRepository.findByFarmIdAndPersonnelIdLive(farmId, personnelId, pageable);
        } else if (statusEnum != null) {
            page = taskRepository.findByFarmIdAndStatusLive(farmId, statusEnum, pageable);
        } else {
            page = taskRepository.findByFarmIdLive(farmId, pageable);
        }
        Map<UUID, String> nameById = helper.resolvePersonnelNames(page.getContent(), farmId);
        return page.map(t -> mapper.toResponse(t, nameById));
    }

    @Override
    @Transactional(readOnly = true)
    public TaskResponse get(UUID id, UUID farmId) {
        return mapper.toResponse(helper.load(id, farmId));
    }

    @Override
    @Transactional
    public TaskResponse update(UUID id, TaskUpdateRequest req, UUID farmId) {
        Task t = helper.load(id, farmId);
        if (t.getStatus() == TaskStatus.CANCELLED) {
            throw new BusinessException("Cannot edit a cancelled task");
        }
        if (t.getStatus() == TaskStatus.COMPLETED
                && req.getPersonnelId() != null
                && !req.getPersonnelId().equals(t.getPersonnelId())) {
            throw new BusinessException("Cannot reassign a completed task");
        }
        if (req.getTitle() != null) t.setTitle(req.getTitle());
        if (req.getDescription() != null) t.setDescription(req.getDescription());
        if (req.getDeadline() != null) t.setDeadline(req.getDeadline());
        if (req.getExpectedHours() != null) t.setExpectedHours(req.getExpectedHours());
        if (req.getPondId() != null) t.setPondId(req.getPondId());
        if (req.getPersonnelId() != null && !req.getPersonnelId().equals(t.getPersonnelId())) {
            Personnel p = assignmentRules.validateAssignable(req.getPersonnelId(), farmId, id);
            if (helper.isAdminPersonnel(p)) {
                throw new BusinessException("Admin users cannot be assigned tasks.");
            }
            t.setPersonnelId(p.getId());
        }
        try {
            return mapper.toResponse(taskRepository.saveAndFlush(t));
        } catch (DataIntegrityViolationException e) {
            if (helper.isOneOpenTaskViolation(e)) {
                throw new BusinessException("The new assignee already has an open task. Finish or cancel it first.");
            }
            throw e;
        }
    }

    @Override
    @Transactional
    public TaskResponse action(UUID id, UUID farmId, UUID actorUserId,
                               boolean isMaster, boolean isAdmin, String action) {
        if (action == null || action.isBlank()) {
            throw new BusinessException("Action is required");
        }
        String a = action.trim().toUpperCase();
        Task t = helper.load(id, farmId);

        if (!isMaster && !isAdmin) {
            helper.assertActorOwnsTask(t, actorUserId, farmId);
        }
        if ("CANCEL".equals(a) && !isMaster) {
            throw new PersonnelAccessDeniedException("Only the farm master can cancel and remove tasks");
        }

        validator.validateAction(t, a);
        LocalDateTime now = LocalDateTime.now();

        switch (a) {
            case "START" -> {
                t.setStatus(TaskStatus.IN_PROGRESS);
                t.setStartTime(now);
                t.setLastResumeTime(now);
            }
            case "PAUSE" -> {
                timeCalculator.accumulateSegment(t, now);
                t.setStopTime(now);
                t.setStatus(TaskStatus.PAUSED);
            }
            case "RESUME", "CONTINUE" -> {
                t.setLastResumeTime(now);
                t.setStopTime(null);
                t.setStatus(TaskStatus.IN_PROGRESS);
            }
            case "STOP" -> {
                timeCalculator.accumulateSegment(t, now);
                t.setStopTime(now);
                t.setStatus(TaskStatus.STOPPED);
            }
            case "SUBMIT" -> {
                if (t.getStatus() == TaskStatus.IN_PROGRESS || t.getStatus() == TaskStatus.PAUSED) {
                    timeCalculator.accumulateSegment(t, now);
                    t.setStopTime(now);
                }
                t.setIsSubmitted(true);
                t.setStatus(TaskStatus.SUBMITTED);
            }
            case "CANCEL" -> {
                t.setStatus(TaskStatus.CANCELLED);
                t.setStopTime(now);
                TaskResponse snapshot = mapper.toResponse(t);
                stagedRepo.clearMovedTaskId(t.getId());
                taskRepository.delete(t);
                log.info("Task {} action=CANCEL — hard deleted by user={} isMaster={}",
                        id, actorUserId, true);
                return snapshot;
            }
        }
        log.info("Task {} action={} by user={} isMaster={} isAdmin={}",
                id, a, actorUserId, isMaster, isAdmin);
        return mapper.toResponse(taskRepository.save(t));
    }

    @Override
    @Transactional
    public TaskResponse validate(UUID id, UUID farmId, UUID adminUserId, boolean approve) {
        Task t = helper.load(id, farmId);
        validator.validateCanValidate(t);
        t.setValidationTime(LocalDateTime.now());
        t.setValidatedByUserId(adminUserId);
        t.setIsSubmitted(false);

        if (approve) {
            t.setIsValidated(true);
            t.setStatus(TaskStatus.COMPLETED);
            helper.findTaskPersonnel(t, farmId)
                    .ifPresent(p -> productivityHelper.rollProductivity(p, t.getActualHours()));
            log.info("Task {} validated (approved) by {}", id, adminUserId);
            return mapper.toResponse(taskRepository.save(t));
        }

        t.setIsValidated(false);
        t.setStatus(TaskStatus.CANCELLED);
        if (t.getStopTime() == null) t.setStopTime(LocalDateTime.now());
        TaskResponse snapshot = mapper.toResponse(t);
        stagedRepo.clearMovedTaskId(t.getId());
        taskRepository.delete(t);
        log.info("Task {} rejected — hard deleted by {}", id, adminUserId);
        return snapshot;
    }

    @Override
    @Transactional
    public void delete(UUID id, UUID farmId) {
        Task t = helper.load(id, farmId);
        if (t.getStatus() == TaskStatus.COMPLETED) {
            throw new BusinessException(
                    "Completed tasks cannot be deleted — they are the productivity "
                            + "audit record for this person. Leave them as completed "
                            + "history or reopen via action=UNCOMPLETED.");
        }
        stagedRepo.clearMovedTaskId(t.getId());
        taskRepository.delete(t);
        log.info("Hard-deleted task {} (final status was {})", id, t.getStatus());
    }

    @Override
    @Transactional(readOnly = true)
    public ProductivityStatsResponse productivity(UUID personnelId, UUID farmId) {
        Personnel p = helper.loadPersonnel(personnelId, farmId);
        if (helper.isAdminPersonnel(p)) {
            throw new BusinessException("Admin users do not have productivity records.");
        }
        List<Task> tasks = taskRepository.findByPersonnelIdAndIsValidatedLive(personnelId, true);
        return productivityHelper.buildStats(p, tasks);
    }

    @Override
    @Transactional
    public void processExpiredTasks() {
        List<Task> expired = taskRepository.findByDeadlineBeforeAndStatus(
                LocalDate.now().minusDays(1), TaskStatus.PENDING);
        expired.forEach(t -> t.setStatus(TaskStatus.UNCOMPLETED));
        if (!expired.isEmpty()) {
            taskRepository.saveAll(expired);
            log.info("Marked {} expired tasks UNCOMPLETED", expired.size());
        }
    }

    @Override
    @Transactional
    public void processUnvalidatedTasks() {
        LocalDateTime cutoff = LocalDateTime.now().minusHours(24);
        List<Task> unvalidated = taskRepository.findSubmittedTasksWithStopTimeBefore(
                TaskStatus.SUBMITTED, cutoff);
        unvalidated.forEach(t -> {
            t.setStatus(TaskStatus.UNCOMPLETED);
            t.setIsValidated(false);
            t.setIsSubmitted(false);
        });
        if (!unvalidated.isEmpty()) {
            taskRepository.saveAll(unvalidated);
            log.info("Marked {} stale unvalidated tasks UNCOMPLETED (cutoff {})",
                    unvalidated.size(), cutoff);
        }
    }

    @Override
    @Transactional
    public void updateDailyProductivity() {
        LocalDateTime since = LocalDate.now().minusDays(30).atStartOfDay();
        List<Personnel> staff = helper.loadAllActiveStaff();
        int updated = 0;
        for (Personnel p : staff) {
            List<Task> validated = taskRepository.findValidatedSince(p.getId(), since);
            if (productivityHelper.applyAndSave(p, productivityHelper.snapshot(validated))) {
                updated++;
            }
        }
        log.info("Daily productivity updated — {} staff scanned, {} changed", staff.size(), updated);
    }

    @Override
    @Transactional
    public void resetProductivityMetrics() {
        int n = helper.bulkResetProductivity();
        log.info("Reset 30-day productivity metrics for {} active staff", n);
    }

    @Override
    @Transactional
    public void processTasksDueForAutoStop() {
        List<Task> running = taskRepository.findTasksDueForAutoStop();
        if (running.isEmpty()) return;
        LocalDateTime now = LocalDateTime.now();
        int processed = 0;
        for (Task t : running) {
            if (timeCalculator.autoStopOne(t, now)) processed++;
        }
        taskRepository.saveAll(running);
        log.info("Auto-stopped {} overdue task(s) out of {} candidates", processed, running.size());
    }

    @Override
    public TaskBulkUploadResponse bulkUpload(MultipartFile file, UUID farmId, UUID userId, String email) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Excel file is required");
        }
        List<TaskExcelParser.ParsedRow> rows;
        try { rows = excelParser.parse(file.getInputStream(), farmId); }
        catch (Exception e) {
            throw new IllegalArgumentException("Failed to read Excel file: " + e.getMessage(), e);
        }
        TaskBulkUploadResponse response = new TaskBulkUploadResponse();
        response.setTotalRows(rows.size());
        for (TaskExcelParser.ParsedRow row : rows) {
            if (row.isError()) {
                response.setFailed(response.getFailed() + 1);
                response.getResults().add(new TaskBulkUploadResponse.RowResult(
                        row.rowNumber(), null, "FAILED", row.error()));
                continue;
            }
            UUID submissionId = UUID.randomUUID();
            try {
                String payload = objectMapper.writeValueAsString(row.request());
                taskProducer.publish(new TaskSubmissionEvent(
                        submissionId, farmId, userId, email, payload, LocalDateTime.now()));
                response.setQueued(response.getQueued() + 1);
                response.getResults().add(new TaskBulkUploadResponse.RowResult(
                        row.rowNumber(), submissionId, "QUEUED", null));
            } catch (Exception e) {
                response.setFailed(response.getFailed() + 1);
                response.getResults().add(new TaskBulkUploadResponse.RowResult(
                        row.rowNumber(), null, "FAILED", e.getMessage()));
            }
        }
        log.info("Bulk task upload for farm {}: total={}, queued={}, failed={}",
                farmId, response.getTotalRows(), response.getQueued(), response.getFailed());
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<StagedTaskResponse> listStaging(UUID farmId, String status, Pageable pageable) {
        Page<StagedTask> page;
        if (status != null && !status.isBlank()) {
            StagedTaskStatus parsed;
            try { parsed = StagedTaskStatus.valueOf(status.trim().toUpperCase()); }
            catch (IllegalArgumentException e) {
                throw new BusinessException("Invalid staging status filter: " + status);
            }
            page = stagedRepo.findByFarmIdAndStatus(farmId, parsed, pageable);
        } else {
            page = stagedRepo.findByFarmId(farmId, pageable);
        }
        return page.map(s -> new StagedTaskResponse(
                s.getId(), s.getFarmId(), s.getStatus().name(),
                s.getValidationErrors(), s.getPayloadJson(),
                s.getSubmittedByUserId(), s.getSubmittedByEmail(),
                s.getSubmittedAt(), s.getLastAttemptAt(), s.getNextRetryAt(),
                s.getProcessedAt(), s.getMovedTaskId(), s.getRetryCount()));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Long> stagingStats(UUID farmId) {
        Map<String, Long> out = new LinkedHashMap<>();
        for (StagedTaskStatus s : StagedTaskStatus.values()) {
            out.put(s.name(), stagedRepo.countByFarmIdAndStatus(farmId, s));
        }
        return out;
    }
}