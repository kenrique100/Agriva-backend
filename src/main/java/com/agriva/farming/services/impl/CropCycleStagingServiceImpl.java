package com.agriva.farming.services.impl;

import com.agriva.farming.kafka.producer.CropCycleProducer;
import com.agriva.farming.mapper.CropCycleMapper;
import com.agriva.farming.model.dto.requests.CropCycleSubmissionEvent;
import com.agriva.farming.model.dto.response.CropBulkUploadResponse;
import com.agriva.farming.model.dto.response.StagedCropCycleResponse;
import com.agriva.farming.model.entity.StagedCropCycle;
import com.agriva.farming.model.enums.StagedCropCycleStatus;
import com.agriva.farming.repository.StagedCropCycleRepository;
import com.agriva.farming.services.CropCycleStagingService;
import com.agriva.farming.utils.CropCycleExcelParser;
import com.agriva.farming.utils.StagedCropCycleStatusParser;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class CropCycleStagingServiceImpl implements CropCycleStagingService {

    private final StagedCropCycleRepository stagedRepo;
    private final CropCycleExcelParser cropCycleExcelParser;
    private final CropCycleProducer cropCycleProducer;
    private final CropCycleMapper cycleMapper;
    private final ObjectMapper objectMapper;

    @Override
    public CropBulkUploadResponse bulkUploadCycles(MultipartFile file, UUID farmId, UUID userId, String email) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Excel file is required");
        }
        List<CropCycleExcelParser.ParsedRow> rows;
        try {
            rows = cropCycleExcelParser.parse(file.getInputStream(), farmId);
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to read Excel file: " + e.getMessage(), e);
        }

        CropBulkUploadResponse response = new CropBulkUploadResponse();
        response.setTotalRows(rows.size());

        for (CropCycleExcelParser.ParsedRow row : rows) {
            if (row.isError()) {
                response.setFailed(response.getFailed() + 1);
                response.getResults().add(new CropBulkUploadResponse.RowResult(
                        row.rowNumber(), null, "FAILED", row.error()));
                continue;
            }
            UUID submissionId = UUID.randomUUID();
            try {
                String payload = objectMapper.writeValueAsString(row.request());
                cropCycleProducer.publish(new CropCycleSubmissionEvent(
                        submissionId, farmId, userId, email, payload, LocalDateTime.now()));
                response.setQueued(response.getQueued() + 1);
                response.getResults().add(new CropBulkUploadResponse.RowResult(
                        row.rowNumber(), submissionId.toString(), "QUEUED", null));
            } catch (Exception e) {
                response.setFailed(response.getFailed() + 1);
                response.getResults().add(new CropBulkUploadResponse.RowResult(
                        row.rowNumber(), null, "FAILED", e.getMessage()));
            }
        }
        log.info("Bulk crop cycle upload for farm {}: total={}, queued={}, failed={}",
                farmId, response.getTotalRows(), response.getQueued(), response.getFailed());
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<StagedCropCycleResponse> listStaging(UUID farmId, String status, Pageable pageable) {
        StagedCropCycleStatus parsed = StagedCropCycleStatusParser.parse(status);
        Page<StagedCropCycle> page = (parsed == null)
                ? stagedRepo.findByFarmId(farmId, pageable)
                : stagedRepo.findByFarmIdAndStatus(farmId, parsed, pageable);
        return page.map(cycleMapper::toStaging);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Long> stagingStats(UUID farmId) {
        Map<String, Long> out = new LinkedHashMap<>();
        for (StagedCropCycleStatus s : StagedCropCycleStatus.values()) {
            out.put(s.name(), stagedRepo.countByFarmIdAndStatus(farmId, s));
        }
        return out;
    }
}