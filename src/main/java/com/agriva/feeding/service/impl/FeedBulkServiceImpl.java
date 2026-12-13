package com.agriva.feeding.service.impl;

import com.agriva.feeding.kafka.submission.FeedSubmissionEvent;
import com.agriva.feeding.kafka.submission.FeedSubmissionPublisher;
import com.agriva.feeding.kafka.submission.FeedSubmissionType;
import com.agriva.feeding.mapper.FeedSubmissionResultMapper;
import com.agriva.feeding.mapper.StagedFeedingMapper;
import com.agriva.feeding.model.dto.request.*;
import com.agriva.feeding.model.dto.response.*;
import com.agriva.feeding.model.entity.*;
import com.agriva.feeding.repository.*;
import com.agriva.feeding.service.FeedBulkService;
import com.agriva.feeding.utils.*;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.models.dto.BatchStatusResponse;
import com.agriva.shared.models.dto.BatchUploadResponse;
import com.agriva.shared.models.enums.StagedStatus;
import com.agriva.shared.utils.BatchParsedRow;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class FeedBulkServiceImpl implements FeedBulkService {

    private final IngredientExcelParser ingredientParser;
    private final FeedFormulationExcelParser formulationParser;
    private final FeedProductionExcelParser productionParser;
    private final FeedFeedingExcelParser feedingParser;
    private final FeedSubmissionPublisher submissionPublisher;
    private final StagedFeedingIngredientRepository stagedIngredientRepo;
    private final StagedFeedingFormulationRepository stagedFormulationRepo;
    private final StagedFeedingProductionRepository stagedProductionRepo;
    private final StagedFeedingEventRepository stagedEventRepo;
    private final StagedFeedingMapper stagedMapper;
    private final FeedSubmissionResultMapper resultMapper;
    private final FeedJsonSerializer jsonSerializer;

    @Override
    public BatchUploadResponse bulkUploadIngredients(MultipartFile file, UUID farmId, UUID userId, String email) {
        List<BatchParsedRow<IngredientSubmissionPayload>> rows =
                parseOrThrow(() -> ingredientParser.parse(file.getInputStream()));

        UUID batchId = UUID.randomUUID();
        BatchUploadResponse resp = newResponse(rows.size(), batchId);

        for (var row : rows) {
            if (row.isError()) {
                resp.setFailed(resp.getFailed() + 1);
                resp.getResults().add(new BatchUploadResponse.RowResult(
                        row.rowNumber(), null, "FAILED", row.error()));
                continue;
            }
            UUID submissionId = UUID.randomUUID();
            try {
                submissionPublisher.publish(new FeedSubmissionEvent(
                        FeedSubmissionType.INGREDIENT,
                        submissionId, farmId, userId, email,
                        jsonSerializer.serialize(row.request()),
                        LocalDateTime.now(), batchId, row.rowNumber()));
                resp.setQueued(resp.getQueued() + 1);
                resp.getResults().add(new BatchUploadResponse.RowResult(
                        row.rowNumber(), submissionId, "QUEUED", null));
            } catch (Exception e) {
                resp.setFailed(resp.getFailed() + 1);
                resp.getResults().add(new BatchUploadResponse.RowResult(
                        row.rowNumber(), null, "FAILED", e.getMessage()));
            }
        }
        log.info("Bulk feed-ingredient upload {} farm={} total={} queued={} failed={}",
                batchId, farmId, resp.getTotalRows(), resp.getQueued(), resp.getFailed());
        return resp;
    }

    @Override
    public BatchUploadResponse bulkUploadFormulations(MultipartFile file, UUID farmId, UUID userId, String email) {
        List<FeedFormulationExcelParser.ParsedRow> rows =
                parseOrThrow(() -> formulationParser.parse(file.getInputStream()));

        UUID batchId = UUID.randomUUID();
        BatchUploadResponse resp = newResponse(rows.size(), batchId);

        for (var row : rows) {
            if (row.isError()) {
                resp.setFailed(resp.getFailed() + 1);
                resp.getResults().add(new BatchUploadResponse.RowResult(
                        row.rowNumber(), null, "FAILED", row.error()));
                continue;
            }
            UUID submissionId = UUID.randomUUID();
            try {
                submissionPublisher.publish(new FeedSubmissionEvent(
                        FeedSubmissionType.FORMULATION,
                        submissionId, farmId, userId, email,
                        jsonSerializer.serialize(row.payload()),
                        LocalDateTime.now(), batchId, row.rowNumber()));
                resp.setQueued(resp.getQueued() + 1);
                resp.getResults().add(new BatchUploadResponse.RowResult(
                        row.rowNumber(), submissionId, "QUEUED", null));
            } catch (Exception e) {
                resp.setFailed(resp.getFailed() + 1);
                resp.getResults().add(new BatchUploadResponse.RowResult(
                        row.rowNumber(), null, "FAILED", e.getMessage()));
            }
        }
        log.info("Bulk feed-formulation upload {} farm={} total={} queued={} failed={}",
                batchId, farmId, resp.getTotalRows(), resp.getQueued(), resp.getFailed());
        return resp;
    }

    @Override
    public BatchUploadResponse bulkUploadProductions(MultipartFile file, UUID farmId, UUID userId, String email) {
        List<FeedProductionExcelParser.ParsedRow> rows =
                parseOrThrow(() -> productionParser.parse(file.getInputStream()));

        UUID batchId = UUID.randomUUID();
        BatchUploadResponse resp = newResponse(rows.size(), batchId);

        for (var row : rows) {
            if (row.isError()) {
                resp.setFailed(resp.getFailed() + 1);
                resp.getResults().add(new BatchUploadResponse.RowResult(
                        row.rowNumber(), null, "FAILED", row.error()));
                continue;
            }
            UUID submissionId = UUID.randomUUID();
            try {
                submissionPublisher.publish(new FeedSubmissionEvent(
                        FeedSubmissionType.PRODUCTION,
                        submissionId, farmId, userId, email,
                        jsonSerializer.serialize(row.payload()),
                        LocalDateTime.now(), batchId, row.rowNumber()));
                resp.setQueued(resp.getQueued() + 1);
                resp.getResults().add(new BatchUploadResponse.RowResult(
                        row.rowNumber(), submissionId, "QUEUED", null));
            } catch (Exception e) {
                resp.setFailed(resp.getFailed() + 1);
                resp.getResults().add(new BatchUploadResponse.RowResult(
                        row.rowNumber(), null, "FAILED", e.getMessage()));
            }
        }
        log.info("Bulk feed-production upload {} farm={} total={} queued={} failed={}",
                batchId, farmId, resp.getTotalRows(), resp.getQueued(), resp.getFailed());
        return resp;
    }

    @Override
    public BatchUploadResponse bulkUploadFeedings(MultipartFile file, UUID farmId, UUID userId, String email) {
        List<FeedFeedingExcelParser.ParsedRow> rows =
                parseOrThrow(() -> feedingParser.parse(file.getInputStream()));

        UUID batchId = UUID.randomUUID();
        BatchUploadResponse resp = newResponse(rows.size(), batchId);

        for (var row : rows) {
            if (row.isError()) {
                resp.setFailed(resp.getFailed() + 1);
                resp.getResults().add(new BatchUploadResponse.RowResult(
                        row.rowNumber(), null, "FAILED", row.error()));
                continue;
            }
            UUID submissionId = UUID.randomUUID();
            try {
                submissionPublisher.publish(new FeedSubmissionEvent(
                        FeedSubmissionType.FEEDING,
                        submissionId, farmId, userId, email,
                        jsonSerializer.serialize(row.payload()),
                        LocalDateTime.now(), batchId, row.rowNumber()));
                resp.setQueued(resp.getQueued() + 1);
                resp.getResults().add(new BatchUploadResponse.RowResult(
                        row.rowNumber(), submissionId, "QUEUED", null));
            } catch (Exception e) {
                resp.setFailed(resp.getFailed() + 1);
                resp.getResults().add(new BatchUploadResponse.RowResult(
                        row.rowNumber(), null, "FAILED", e.getMessage()));
            }
        }
        log.info("Bulk feed-feeding upload {} farm={} total={} queued={} failed={}",
                batchId, farmId, resp.getTotalRows(), resp.getQueued(), resp.getFailed());
        return resp;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<StagedFeedingIngredientResponse> listStagedIngredients(UUID farmId, String status, Pageable pageable) {
        var page = (status == null || status.isBlank())
                ? stagedIngredientRepo.findByFarmId(farmId, pageable)
                : stagedIngredientRepo.findByFarmIdAndStatus(farmId, parseStatus(status), pageable);
        return page.map(stagedMapper::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<StagedFeedingFormulationResponse> listStagedFormulations(UUID farmId, String status, Pageable pageable) {
        var page = (status == null || status.isBlank())
                ? stagedFormulationRepo.findByFarmId(farmId, pageable)
                : stagedFormulationRepo.findByFarmIdAndStatus(farmId, parseStatus(status), pageable);
        return page.map(stagedMapper::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<StagedFeedingProductionResponse> listStagedProductions(UUID farmId, String status, Pageable pageable) {
        var page = (status == null || status.isBlank())
                ? stagedProductionRepo.findByFarmId(farmId, pageable)
                : stagedProductionRepo.findByFarmIdAndStatus(farmId, parseStatus(status), pageable);
        return page.map(stagedMapper::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<StagedFeedingEventResponse> listStagedFeedings(UUID farmId, String status, Pageable pageable) {
        var page = (status == null || status.isBlank())
                ? stagedEventRepo.findByFarmId(farmId, pageable)
                : stagedEventRepo.findByFarmIdAndStatus(farmId, parseStatus(status), pageable);
        return page.map(stagedMapper::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public BatchStatusResponse bulkStatusIngredients(UUID batchId, UUID farmId) {
        List<StagedFeedingIngredient> rows =
                stagedIngredientRepo.findByFarmIdAndBatchIdOrderByRowNumberAsc(farmId, batchId);
        return resultMapper.buildBatchStatus(batchId, rows, StagedFeedingIngredient::getStatus,
                StagedFeedingIngredient::getRowNumber,
                StagedFeedingIngredient::getId,
                StagedFeedingIngredient::getValidationErrors);
    }

    @Override
    @Transactional(readOnly = true)
    public BatchStatusResponse bulkStatusFormulations(UUID batchId, UUID farmId) {
        List<StagedFeedingFormulation> rows =
                stagedFormulationRepo.findByFarmIdAndBatchIdOrderByRowNumberAsc(farmId, batchId);
        return resultMapper.buildBatchStatus(batchId, rows, StagedFeedingFormulation::getStatus,
                StagedFeedingFormulation::getRowNumber,
                StagedFeedingFormulation::getId,
                StagedFeedingFormulation::getValidationErrors);
    }

    @Override
    @Transactional(readOnly = true)
    public BatchStatusResponse bulkStatusProductions(UUID batchId, UUID farmId) {
        List<StagedFeedingProduction> rows =
                stagedProductionRepo.findByFarmIdAndBatchIdOrderByRowNumberAsc(farmId, batchId);
        return resultMapper.buildBatchStatus(batchId, rows, StagedFeedingProduction::getStatus,
                StagedFeedingProduction::getRowNumber,
                StagedFeedingProduction::getId,
                StagedFeedingProduction::getValidationErrors);
    }

    @Override
    @Transactional(readOnly = true)
    public BatchStatusResponse bulkStatusFeedings(UUID batchId, UUID farmId) {
        List<StagedFeedingEvent> rows =
                stagedEventRepo.findByFarmIdAndBatchIdOrderByRowNumberAsc(farmId, batchId);
        return resultMapper.buildBatchStatus(batchId, rows, StagedFeedingEvent::getStatus,
                StagedFeedingEvent::getRowNumber,
                StagedFeedingEvent::getId,
                StagedFeedingEvent::getValidationErrors);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Long> ingredientsStats(UUID farmId) {
        return stats(stagedIngredientRepo::countByFarmIdAndStatus, farmId);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Long> formulationsStats(UUID farmId) {
        return stats(stagedFormulationRepo::countByFarmIdAndStatus, farmId);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Long> productionsStats(UUID farmId) {
        return stats(stagedProductionRepo::countByFarmIdAndStatus, farmId);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Long> feedingsStats(UUID farmId) {
        return stats(stagedEventRepo::countByFarmIdAndStatus, farmId);
    }

    @FunctionalInterface
    private interface StagedStatusCounter {
        long count(UUID farmId, StagedStatus status);
    }

    private Map<String, Long> stats(StagedStatusCounter counter, UUID farmId) {
        Map<String, Long> out = new LinkedHashMap<>();
        for (StagedStatus s : StagedStatus.values()) {
            out.put(s.name(), counter.count(farmId, s));
        }
        return out;
    }

    private static BatchUploadResponse newResponse(int totalRows, UUID batchId) {
        BatchUploadResponse resp = new BatchUploadResponse();
        resp.setBatchId(batchId);
        resp.setTotalRows(totalRows);
        return resp;
    }

    private static StagedStatus parseStatus(String raw) {
        try {
            return StagedStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BusinessException(
                    "Invalid status: '" + raw + "'. Allowed: "
                            + Arrays.toString(StagedStatus.values()));
        }
    }

    private static <T> List<T> parseOrThrow(ParserCall<T> call) {
        if (call == null) throw new IllegalArgumentException("Excel file is required");
        try { return call.parse(); }
        catch (java.io.IOException e) {
            throw new IllegalArgumentException("Failed to read Excel: " + e.getMessage(), e);
        }
    }

    @FunctionalInterface
    private interface ParserCall<T> {
        List<T> parse() throws java.io.IOException;
    }
}