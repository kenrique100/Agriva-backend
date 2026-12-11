package com.agriva.farming.services;

import com.agriva.farming.model.dto.requests.CropRequest;
import com.agriva.farming.model.dto.response.CropBulkUploadResponse;
import com.agriva.farming.model.dto.response.CropResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

public interface CropService {

    List<CropResponse> getCrops(UUID farmId);

    CropResponse createCrop(CropRequest req, UUID farmId);

    CropResponse updateCrop(UUID id, CropRequest req, UUID farmId);

    void deleteCrop(UUID id, UUID farmId);

    CropBulkUploadResponse bulkUploadCrops(MultipartFile file, UUID farmId);
}