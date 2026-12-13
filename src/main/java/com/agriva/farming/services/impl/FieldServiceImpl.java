package com.agriva.farming.services.impl;

import com.agriva.farming.mapper.FieldMapper;
import com.agriva.farming.model.dto.requests.FieldRequest;
import com.agriva.farming.model.dto.response.CropBulkUploadResponse;
import com.agriva.farming.model.dto.response.FieldResponse;
import com.agriva.farming.model.entity.Field;
import com.agriva.farming.repository.FieldRepository;
import com.agriva.farming.services.FieldService;
import com.agriva.farming.utils.CropCycleValidator;
import com.agriva.farming.utils.FieldExcelParser;
import com.agriva.farming.utils.FieldValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class FieldServiceImpl implements FieldService {

    private final FieldRepository fieldRepo;
    private final FieldValidator fieldValidator;
    private final CropCycleValidator cycleValidator;
    private final FieldExcelParser fieldExcelParser;
    private final FieldMapper mapper;

    @Override
    @Transactional(readOnly = true)
    public List<FieldResponse> getFields(UUID farmId) {
        return fieldRepo.findByFarmId(farmId).stream()
                .map(mapper::toResponse).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public FieldResponse createField(FieldRequest req, UUID farmId) {
        fieldValidator.validateCreate(req, farmId);
        Field f = Field.builder()
                .farmId(farmId).name(req.getName())
                .sizeHectares(req.getSizeHectares()).soilType(req.getSoilType())
                .build();
        return mapper.toResponse(fieldRepo.save(f));
    }

    @Override
    @Transactional
    public FieldResponse updateField(UUID id, FieldRequest req, UUID farmId) {
        Field field = fieldValidator.load(id, farmId);
        fieldValidator.validateUpdate(field, req, farmId);
        field.setName(req.getName());
        field.setSizeHectares(req.getSizeHectares());
        field.setSoilType(req.getSoilType());
        return mapper.toResponse(fieldRepo.save(field));
    }

    @Override
    @Transactional
    public void deleteField(UUID id, UUID farmId) {
        Field field = fieldValidator.load(id, farmId);
        cycleValidator.validateFieldHasNoCycles(id);
        fieldRepo.delete(field);
        log.info("Deleted field {} from farm {}", id, farmId);
    }

    @Override
    @Transactional
    public CropBulkUploadResponse bulkUploadFields(MultipartFile file, UUID farmId) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Excel file is required");
        }
        List<FieldExcelParser.ParsedRow> rows;
        try {
            rows = fieldExcelParser.parse(file.getInputStream());
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to read Excel file: " + e.getMessage(), e);
        }

        CropBulkUploadResponse response = new CropBulkUploadResponse();
        response.setTotalRows(rows.size());
        for (FieldExcelParser.ParsedRow row : rows) {
            if (row.isError()) {
                response.setFailed(response.getFailed() + 1);
                response.getResults().add(new CropBulkUploadResponse.RowResult(
                        row.rowNumber(), null, "FAILED", row.error()));
                continue;
            }
            try {
                fieldValidator.validateCreate(row.request(), farmId);
                Field f = Field.builder()
                        .farmId(farmId).name(row.request().getName())
                        .sizeHectares(row.request().getSizeHectares())
                        .soilType(row.request().getSoilType())
                        .build();
                Field saved = fieldRepo.save(f);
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