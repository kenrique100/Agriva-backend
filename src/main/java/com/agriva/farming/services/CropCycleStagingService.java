package com.agriva.farming.services;

import com.agriva.farming.model.dto.response.CropBulkUploadResponse;
import com.agriva.farming.model.dto.response.StagedCropCycleResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;
import java.util.UUID;

public interface CropCycleStagingService {

    CropBulkUploadResponse bulkUploadCycles(MultipartFile file, UUID farmId, UUID userId, String email);

    Page<StagedCropCycleResponse> listStaging(UUID farmId, String status, Pageable pageable);

    Map<String, Long> stagingStats(UUID farmId);
}