package com.agriva.personnel.models.dto.request;

import com.agriva.personnel.models.enums.PersonnelStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.Duration;
import java.time.LocalDate;

@Data
public class PersonnelStatusUpdateRequest {

    @NotNull(message = "Status is required")
    private PersonnelStatus status;

    private LocalDate leaveStartDate;

    private LocalDate expectedReturnDate;

    private Duration suspensionDuration;
}