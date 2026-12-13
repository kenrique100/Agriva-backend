package com.agriva.farming.services.impl;

import com.agriva.farming.mapper.CropMapper;
import com.agriva.farming.model.dto.requests.CropRequest;
import com.agriva.farming.model.dto.response.CropBulkUploadResponse;
import com.agriva.farming.model.dto.response.CropResponse;
import com.agriva.farming.model.entity.Crop;
import com.agriva.farming.repository.CropRepository;
import com.agriva.farming.services.CropService;
import com.agriva.farming.utils.CropCycleValidator;
import com.agriva.farming.utils.CropExcelParser;
import com.agriva.farming.utils.CropValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CropServiceImpl implements CropService {

    private final CropRepository cropRepo;
    private final CropValidator cropValidator;
    private final CropCycleValidator cycleValidator;
    private final CropExcelParser cropExcelParser;
    private final CropMapper mapper;

    @Override
    @Transactional(readOnly = true)
    public List<CropResponse> getCrops(UUID farmId) {
        return cropRepo.findByFarmId(farmId).stream()
                .map(mapper::toResponse).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public CropResponse createCrop(CropRequest req, UUID farmId) {
        cropValidator.validateCreate(req);
        Crop c = Crop.builder()
                .farmId(farmId).name(req.getName())
                .variety(req.getVariety())
                .expectedDaysToHarvest(req.getExpectedDaysToHarvest())
                .build();
        return mapper.toResponse(cropRepo.save(c));
    }

    @Override
    @Transactional
    public CropResponse updateCrop(UUID id, CropRequest req, UUID farmId) {
        Crop crop = cropValidator.load(id, farmId);
        cropValidator.validateUpdate(req);
        crop.setName(req.getName());
        crop.setVariety(req.getVariety());
        crop.setExpectedDaysToHarvest(req.getExpectedDaysToHarvest());
        return mapper.toResponse(cropRepo.save(crop));
    }

    @Override
    @Transactional
    public void deleteCrop(UUID id, UUID farmId) {
        Crop crop = cropValidator.load(id, farmId);
        cycleValidator.validateCropHasNoCycles(id);
        cropRepo.delete(crop);
    }

    @Override
    @Transactional
    public CropBulkUploadResponse bulkUploadCrops(MultipartFile file, UUID farmId) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Excel file is required");
        }
        List<CropExcelParser.ParsedRow> rows;
        try {
            rows = cropExcelParser.parse(file.getInputStream());
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to read Excel file: " + e.getMessage(), e);
        }

        CropBulkUploadResponse response = new CropBulkUploadResponse();
        response.setTotalRows(rows.size());
        for (CropExcelParser.ParsedRow row : rows) {
            if (row.isError()) {
                response.setFailed(response.getFailed() + 1);
                response.getResults().add(new CropBulkUploadResponse.RowResult(
                        row.rowNumber(), null, "FAILED", row.error()));
                continue;
            }
            try {
                cropValidator.validateCreate(row.request());
                Crop c = Crop.builder()
                        .farmId(farmId).name(row.request().getName())
                        .variety(row.request().getVariety())
                        .expectedDaysToHarvest(row.request().getExpectedDaysToHarvest())
                        .build();
                Crop saved = cropRepo.save(c);
                response.setCreated(response.getCreated() + 1);
                response.getResults().add(new CropBulkUploadResponse.RowResult(
                        row.rowNumber(), saved.getId().toString(), "CREATED", null));
            } catch (Exception e) {
                response.setFailed(response.getFailed() + 1);
                response.getResults().add(new CropBulkUploadResponse.RowResult(
                        row.rowNumber(), null, "FAILED", e.getMessage()));
            }
        }
        return response;
    }
}