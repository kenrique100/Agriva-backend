package com.agriva.farming.services;

import com.agriva.farming.model.dto.requests.FieldRequest;
import com.agriva.farming.model.dto.response.CropBulkUploadResponse;
import com.agriva.farming.model.dto.response.FieldResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

public interface FieldService {

    List<FieldResponse> getFields(UUID farmId);

    FieldResponse createField(FieldRequest req, UUID farmId);

    FieldResponse updateField(UUID id, FieldRequest req, UUID farmId);

    void deleteField(UUID id, UUID farmId);

    CropBulkUploadResponse bulkUploadFields(MultipartFile file, UUID farmId);
}