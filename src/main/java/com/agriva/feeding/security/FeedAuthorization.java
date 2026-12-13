package com.agriva.feeding.security;

import com.agriva.feeding.port.ConsumerType;
import com.agriva.personnel.models.enums.Department;
import com.agriva.personnel.repository.PersonnelRepository;
import com.agriva.shared.security.AuthenticatedUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component("feedAuthorization")
@RequiredArgsConstructor
public class FeedAuthorization {

    private final PersonnelRepository personnelRepository;

    public boolean canRecordFeeding(AuthenticatedUser principal, ConsumerType consumerType) {
        if (principal == null || consumerType == null) return false;
        if (principal.isMasterOrAdmin()) return true;
        return personnelRepository.findByUserIdLive(principal.userId())
                .map(p -> departmentMatches(p.getDepartment(), consumerType))
                .orElse(false);
    }

    private boolean departmentMatches(Department department, ConsumerType consumerType) {
        if (department == null) return false;
        return switch (consumerType) {
            case FISHERY, POULTRY, LIVESTOCK -> department.name().equals(consumerType.name());
            case OTHER -> false;
        };
    }
}