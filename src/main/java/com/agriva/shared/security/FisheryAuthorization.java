package com.agriva.shared.security;

import com.agriva.personnel.models.enums.Department;
import com.agriva.personnel.repository.PersonnelRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component("fisheryAuthorization")
@RequiredArgsConstructor
public class FisheryAuthorization {

    private final PersonnelRepository personnelRepository;

    public boolean canRecordMortality(AuthenticatedUser principal) {
        return hasFisheryAccess(principal);
    }

    public boolean canRecordGrowthSample(AuthenticatedUser principal) {
        return hasFisheryAccess(principal);
    }

    public boolean canRecordFeeding(AuthenticatedUser principal) {
        return hasFisheryAccess(principal);
    }

    private boolean hasFisheryAccess(AuthenticatedUser principal) {
        if (principal == null) return false;
        if (principal.isMasterOrAdmin()) return true;

        return personnelRepository.findByUserIdLive(principal.userId())
                .map(p -> p.getDepartment() == Department.FISHERY)
                .orElse(false);
    }
}