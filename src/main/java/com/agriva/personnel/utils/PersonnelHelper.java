package com.agriva.personnel.utils;

import com.agriva.personnel.models.entity.Personnel;
import com.agriva.personnel.models.entity.PersonnelStatusHistory;
import com.agriva.personnel.models.enums.PersonnelStatus;
import com.agriva.personnel.repository.PersonnelRepository;
import com.agriva.personnel.repository.PersonnelStatusHistoryRepository;
import com.agriva.shared.exception.PersonnelNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class PersonnelHelper {

    private final PersonnelRepository personnelRepository;
    private final PersonnelStatusHistoryRepository historyRepository;

    public Personnel load(UUID id, UUID farmId) {
        return personnelRepository.findByIdAndFarmIdLive(id, farmId)
                .orElseThrow(() -> new PersonnelNotFoundException(
                        "Personnel not found with ID: " + id));
    }

    public void closeCurrentHistory(Personnel personnel, LocalDateTime end) {
        historyRepository.findByPersonnelIdAndEndTimestampIsNull(personnel.getId())
                .ifPresent(h -> {
                    h.setEndTimestamp(end);
                    h.setActualDuration(Duration.between(h.getStartTimestamp(), end));
                    historyRepository.save(h);
                });
    }

    public PersonnelStatusHistory openHistory(Personnel personnel,
                                              PersonnelStatus status,
                                              LocalDateTime start,
                                              Duration allocated,
                                              LocalDateTime expectedEnd) {
        PersonnelStatusHistory h = PersonnelStatusHistory.builder()
                .personnel(personnel)
                .status(status)
                .startTimestamp(start)
                .allocatedDuration(allocated)
                .expectedEndTimestamp(expectedEnd)
                .build();
        return historyRepository.save(h);
    }
}