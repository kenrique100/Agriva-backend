package com.agriva.personnel.utils;

import com.agriva.payroll.mapper.SalaryMapper;
import com.agriva.payroll.repository.SalaryPaymentRepository;
import com.agriva.personnel.mapper.PersonnelMapper;
import com.agriva.personnel.models.dto.response.PersonnelProfileResponse;
import com.agriva.personnel.models.dto.response.PersonnelStatusHistoryResponse;
import com.agriva.personnel.models.entity.Personnel;
import com.agriva.personnel.repository.PersonnelStatusHistoryRepository;
import com.agriva.task.mapper.TaskMapper;
import com.agriva.task.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class PersonnelProfileHelper {

    private final PersonnelStatusHistoryRepository historyRepository;
    private final TaskRepository taskRepository;
    private final SalaryPaymentRepository salaryRepository;
    private final PersonnelMapper mapper;
    private final TaskMapper taskMapper;
    private final SalaryMapper salaryMapper;

    public PersonnelProfileResponse buildProfile(Personnel p) {
        List<PersonnelStatusHistoryResponse> history =
                historyRepository.findByPersonnelIdOrderByStartTimestampDesc(p.getId())
                        .stream().map(mapper::toHistoryResponse).toList();

        return PersonnelProfileResponse.builder()
                .personnel(mapper.toResponse(p))
                .statusHistory(history)
                .tasks(taskRepository.findByPersonnelIdLive(p.getId())
                        .stream().map(taskMapper::toResponse).toList())
                .salaryPayments(salaryRepository.findByPersonnelId(p.getId())
                        .stream().map(salaryMapper::toResponse).toList())
                .build();
    }
}