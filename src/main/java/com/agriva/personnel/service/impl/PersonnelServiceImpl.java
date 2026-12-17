package com.agriva.personnel.service.impl;

import com.agriva.file.service.FileStorageService;
import com.agriva.identity.models.entity.User;
import com.agriva.identity.repository.AuthRepository;
import com.agriva.payroll.repository.SalaryPaymentRepository;
import com.agriva.personnel.mapper.PersonnelMapper;
import com.agriva.personnel.models.dto.request.PersonnelStatusUpdateRequest;
import com.agriva.personnel.models.dto.request.PersonnelUpdateRequest;
import com.agriva.personnel.models.dto.response.PersonnelProfileResponse;
import com.agriva.personnel.models.dto.response.PersonnelResponse;
import com.agriva.personnel.models.dto.response.PersonnelStatusHistoryResponse;
import com.agriva.personnel.models.entity.Personnel;
import com.agriva.personnel.models.enums.PersonnelStatus;
import com.agriva.personnel.repository.PersonnelRepository;
import com.agriva.personnel.repository.PersonnelStatusHistoryRepository;
import com.agriva.personnel.service.PersonnelService;
import com.agriva.personnel.utils.PersonnelHelper;
import com.agriva.personnel.utils.PersonnelProfileHelper;
import com.agriva.personnel.utils.PersonnelValidator;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.PersonnelNotFoundException;
import com.agriva.shared.security.RoleConstants;
import com.agriva.task.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PersonnelServiceImpl implements PersonnelService {

    private final PersonnelRepository personnelRepository;
    private final PersonnelStatusHistoryRepository historyRepository;
    private final TaskRepository taskRepository;
    private final SalaryPaymentRepository salaryRepository;
    private final AuthRepository authRepository;
    private final PersonnelValidator validator;
    private final PersonnelMapper mapper;
    private final PersonnelHelper helper;
    private final PersonnelProfileHelper profileHelper;
    private final FileStorageService fileStorageService;

    private boolean isAdminPersonnel(Personnel p) {
        if (p == null || p.getUserId() == null) return false;
        return authRepository.findById(p.getUserId())
                .map(u -> RoleConstants.ADMIN.equals(u.getRole()))
                .orElse(false);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PersonnelResponse> list(UUID farmId, PersonnelStatus status, Pageable pageable) {
        Page<Personnel> page = status == null
                ? personnelRepository.findStaffByFarmIdLive(farmId, pageable)
                : personnelRepository.findStaffByFarmIdAndStatusLive(farmId, status, pageable);
        // Admin users are not personnel — filter them out of listings.
        List<PersonnelResponse> filtered = page.getContent().stream()
                .filter(p -> !isAdminPersonnel(p))
                .map(mapper::toResponse)
                .toList();
        long total = page.getTotalElements() - (page.getNumberOfElements() - filtered.size());
        return new PageImpl<>(filtered, pageable, Math.max(total, filtered.size()));
    }

    @Override
    @Transactional(readOnly = true)
    public PersonnelResponse get(UUID id, UUID farmId) {
        Personnel p = helper.load(id, farmId);
        if (isAdminPersonnel(p)) {
            throw new PersonnelNotFoundException("Personnel not found: " + id);
        }
        return mapper.toResponse(p);
    }

    @Override
    @Transactional(readOnly = true)
    public PersonnelProfileResponse getProfile(UUID id, UUID farmId) {
        Personnel p = helper.load(id, farmId);
        if (isAdminPersonnel(p)) {
            throw new PersonnelNotFoundException("Personnel not found: " + id);
        }
        return profileHelper.buildProfile(p);
    }

    @Override
    @Transactional(readOnly = true)
    public PersonnelProfileResponse getOwnProfile(UUID userId) {
        Personnel p = personnelRepository.findByUserIdLive(userId)
                .orElseThrow(() -> new PersonnelNotFoundException(
                        "No personnel record linked to this user"));
        if (isAdminPersonnel(p)) {
            throw new PersonnelNotFoundException(
                    "No personnel record linked to this user");
        }
        return profileHelper.buildProfile(p);
    }

    @Override
    @Transactional
    public PersonnelResponse update(UUID id, PersonnelUpdateRequest req, UUID farmId) {
        Personnel p = helper.load(id, farmId);
        if (isAdminPersonnel(p)) {
            throw new BusinessException("Admin users cannot be modified via the personnel endpoint.");
        }
        validator.validateUpdate(p, req);

        if (Boolean.TRUE.equals(p.getIsFarmOwner())
                && req.getDepartment() != null
                && req.getDepartment() != p.getDepartment()) {
            throw new BusinessException("The farm owner's department cannot be changed.");
        }

        if (req.getName() != null && !req.getName().isBlank()) p.setName(req.getName());
        if (req.getGender() != null) p.setGender(req.getGender());
        if (req.getDateOfBirth() != null) p.setDateOfBirth(req.getDateOfBirth());
        if (req.getEmail() != null) p.setEmail(req.getEmail());
        if (req.getNationalId() != null) p.setNationalId(req.getNationalId());
        if (req.getPhoneNumber() != null) p.setPhoneNumber(req.getPhoneNumber());
        if (req.getDepartment() != null) p.setDepartment(req.getDepartment());
        if (req.getDateOfEmployment() != null) p.setDateOfEmployment(req.getDateOfEmployment());

        return mapper.toResponse(personnelRepository.save(p));
    }

    @Override
    @Transactional
    public PersonnelResponse changeStatus(UUID id, PersonnelStatusUpdateRequest req, UUID farmId) {
        Personnel p = helper.load(id, farmId);
        if (isAdminPersonnel(p)) {
            throw new BusinessException("Admin users cannot have their status changed here.");
        }

        if (Boolean.TRUE.equals(p.getIsFarmOwner())) {
            throw new BusinessException("The farm owner's status cannot be changed here.");
        }

        validator.validateStatusTransition(p, req.getStatus());
        validator.validateStatusPayload(req);

        LocalDateTime now = LocalDateTime.now();
        helper.closeCurrentHistory(p, now);

        PersonnelStatus newStatus = req.getStatus();
        p.setStatusChangeTimestamp(now);
        p.setStatusExpiration(null);
        p.setSuspensionDuration(null);
        p.setTerminationTimestamp(null);

        Duration allocated = null;
        LocalDateTime expectedEnd = null;

        switch (newStatus) {
            case ON_LEAVE -> {
                LocalDateTime ret = req.getExpectedReturnDate().atStartOfDay();
                p.setStatusExpiration(ret);
                expectedEnd = ret;
                allocated = Duration.between(
                        req.getLeaveStartDate().atStartOfDay(), ret);
            }
            case SUSPENDED -> {
                LocalDateTime end = now.plus(req.getSuspensionDuration());
                p.setSuspensionDuration(req.getSuspensionDuration());
                p.setStatusExpiration(end);
                allocated = req.getSuspensionDuration();
                expectedEnd = end;
            }
            case TERMINATED -> p.setTerminationTimestamp(now);
            default -> { }
        }
        p.setStatus(newStatus);
        personnelRepository.save(p);
        helper.openHistory(p, newStatus, now, allocated, expectedEnd);
        log.info("Personnel {} status -> {}", id, newStatus);
        return mapper.toResponse(p);
    }

    @Override
    @Transactional
    public void delete(UUID id, UUID farmId) {
        Personnel p = helper.load(id, farmId);
        if (isAdminPersonnel(p)) {
            throw new BusinessException("Admin users cannot be deleted via the personnel endpoint.");
        }
        User user = authRepository.findById(p.getUserId())
                .orElseThrow(() -> new BusinessException("Linked user not found"));

        if (Boolean.TRUE.equals(p.getIsFarmOwner())
                || RoleConstants.MASTER.equals(user.getRole())) {
            throw new BusinessException(
                    "Cannot delete the farm owner via the personnel endpoint. "
                            + "Delete the farm or the account instead.");
        }

        LocalDateTime now = LocalDateTime.now();
        p.setDeletedAt(now);
        personnelRepository.save(p);

        user.setDeletedAt(now);
        authRepository.save(user);

        log.info("Soft-deleted personnel {} and user {} from farm {}", id, user.getId(), farmId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PersonnelStatusHistoryResponse> getStatusHistory(UUID id, UUID farmId) {
        Personnel p = helper.load(id, farmId);
        if (isAdminPersonnel(p)) {
            throw new PersonnelNotFoundException("Personnel not found: " + id);
        }
        return historyRepository.findByPersonnelIdOrderByStartTimestampDesc(id)
                .stream().map(mapper::toHistoryResponse).toList();
    }

    @Override
    @Transactional
    public PersonnelResponse uploadPicture(UUID id, UUID farmId, MultipartFile file) {
        Personnel p = helper.load(id, farmId);
        if (isAdminPersonnel(p)) {
            throw new BusinessException("Admin users cannot have personnel pictures.");
        }
        String oldPath = p.getProfilePicturePath();

        String stored = fileStorageService.storeImage(file);
        p.setProfilePicturePath(stored);
        personnelRepository.save(p);

        deleteFileQuietly(oldPath, "previous picture", id);
        return mapper.toResponse(p);
    }

    @Override
    @Transactional
    public void deletePicture(UUID id, UUID farmId) {
        Personnel p = helper.load(id, farmId);
        if (isAdminPersonnel(p)) {
            throw new BusinessException("Admin users cannot have personnel pictures.");
        }
        String path = p.getProfilePicturePath();
        String thumb = p.getProfilePictureThumbnailPath();

        p.setProfilePicturePath(null);
        p.setProfilePictureThumbnailPath(null);
        personnelRepository.save(p);

        deleteFileQuietly(path, "picture", id);
        deleteFileQuietly(thumb, "thumbnail", id);
        log.info("Personnel {} profile pictures cleared", id);
    }

    @Override
    @Transactional
    public void reactivateExpired(LocalDateTime now) {
        List<Personnel> expired = personnelRepository.findExpiredByStatusIn(
                now, List.of(PersonnelStatus.ON_LEAVE, PersonnelStatus.SUSPENDED));
        if (expired.isEmpty()) return;

        for (Personnel p : expired) {
            helper.closeCurrentHistory(p, now);
            p.setStatus(PersonnelStatus.ACTIVE);
            p.setStatusExpiration(null);
            p.setSuspensionDuration(null);
            p.setStatusChangeTimestamp(now);
            personnelRepository.save(p);
            helper.openHistory(p, PersonnelStatus.ACTIVE, now, null, null);
        }
        log.info("Auto-reactivated {} personnel", expired.size());
    }

    @Override
    @Transactional
    public void purgeTerminated(LocalDateTime now) {
        LocalDateTime cutoff = now.minusHours(72);
        personnelRepository.findTerminatedBefore(PersonnelStatus.TERMINATED, cutoff)
                .forEach(p -> {
                    try {
                        deleteFileQuietly(p.getProfilePicturePath(), "picture", p.getId());
                        deleteFileQuietly(p.getProfilePictureThumbnailPath(), "thumbnail", p.getId());

                        taskRepository.deleteByPersonnelId(p.getId());
                        salaryRepository.deleteByPersonnelId(p.getId());
                        historyRepository.deleteByPersonnelId(p.getId());
                        personnelRepository.delete(p);
                        log.info("Purged terminated personnel {} and cleaned up files", p.getId());
                    } catch (Exception e) {
                        log.error("Purge failed for personnel {}: {}", p.getId(), e.getMessage());
                    }
                });
    }

    private void deleteFileQuietly(String path, String kind, UUID personnelId) {
        if (path == null) return;
        try {
            fileStorageService.delete(path);
        } catch (Exception e) {
            log.warn("Failed to delete {} {} for personnel {}: {}",
                    kind, path, personnelId, e.getMessage());
        }
    }
}