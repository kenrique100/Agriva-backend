package com.agriva.personnel.adapter;

import com.agriva.identity.port.UserPersonnelPort;
import com.agriva.personnel.models.entity.Personnel;
import com.agriva.personnel.models.enums.Department;
import com.agriva.personnel.models.enums.Gender;
import com.agriva.personnel.models.enums.PersonnelStatus;
import com.agriva.personnel.repository.PersonnelRepository;
import com.agriva.personnel.utils.PersonnelHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class UserPersonnelAdapter implements UserPersonnelPort {

    private final PersonnelRepository personnelRepository;
    private final PersonnelHelper helper;

    @Override
    public void createPersonnelForRegisteredUser(
            UUID userId, UUID farmId, String name, String email,
            String phoneNumber, LocalDate dateOfBirth, Gender gender,
            String nationalId, Department department, boolean farmOwner) {

        if (personnelRepository.findByUserIdLive(userId).isPresent()) {
            log.debug("Personnel already exists for user {} — skipping create", userId);
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        String displayName = (name == null || name.isBlank()) ? email : name;

        Personnel p = Personnel.builder()
                .userId(userId)
                .farmId(farmId)
                .name(displayName)
                .email(email)
                .phoneNumber(phoneNumber)
                .dateOfBirth(dateOfBirth)
                .gender(gender)
                .nationalId(nationalId)
                .department(department)
                .dateOfEmployment(LocalDate.now())
                .isFarmOwner(farmOwner)
                .status(PersonnelStatus.ACTIVE)
                .statusChangeTimestamp(now)
                .build();
        Personnel saved = personnelRepository.save(p);

        helper.openHistory(saved, PersonnelStatus.ACTIVE, now, null, null);

        log.info("Created personnel {} for user {} on farm {} (owner={})",
                saved.getId(), userId, farmId, farmOwner);
    }

    @Override
    public void deactivatePersonnelForUser(UUID userId) {
        Optional<Personnel> pOpt = personnelRepository.findByUserIdLive(userId);
        if (pOpt.isEmpty()) {
            log.debug("No live personnel for user {} — skipping deactivate", userId);
            return;
        }

        Personnel p = pOpt.get();
        if (p.getStatus() == PersonnelStatus.INACTIVE
                || p.getStatus() == PersonnelStatus.TERMINATED) {
            log.debug("Personnel {} for user {} already in terminal status {}",
                    p.getId(), userId, p.getStatus());
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        helper.closeCurrentHistory(p, now);

        p.setStatus(PersonnelStatus.INACTIVE);
        p.setStatusChangeTimestamp(now);
        p.setStatusExpiration(null);
        p.setSuspensionDuration(null);
        personnelRepository.save(p);

        helper.openHistory(p, PersonnelStatus.INACTIVE, now, null, null);

        log.info("Deactivated personnel {} for user {}", p.getId(), userId);
    }
}