package com.agriva.identity.port;

import com.agriva.personnel.models.enums.Department;
import com.agriva.personnel.models.enums.Gender;

import java.time.LocalDate;
import java.util.UUID;

public interface UserPersonnelPort {

    void createPersonnelForRegisteredUser(
            UUID userId, UUID farmId, String name, String email,
            String phoneNumber, LocalDate dateOfBirth, Gender gender,
            String nationalId, Department department, boolean farmOwner);

    void deactivatePersonnelForUser(UUID userId);
}