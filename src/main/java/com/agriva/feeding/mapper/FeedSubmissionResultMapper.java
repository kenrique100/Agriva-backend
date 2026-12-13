package com.agriva.feeding.mapper;

import com.agriva.shared.exception.ResourceNotFoundException;
import com.agriva.shared.models.dto.BatchStatusResponse;
import com.agriva.shared.models.enums.StagedStatus;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

@Component
public class FeedSubmissionResultMapper {

    public <T> BatchStatusResponse buildBatchStatus(
            UUID batchId,
            List<T> rows,
            Function<T, StagedStatus> statusFn,
            Function<T, Integer> rowNumberFn,
            Function<T, UUID> idFn,
            Function<T, String> errorFn) {

        if (rows.isEmpty()) {
            throw new ResourceNotFoundException("Batch not found: " + batchId);
        }

        int pending = 0, moved = 0, failed = 0;
        List<BatchStatusResponse.FailedRow> failedRows = new ArrayList<>();

        for (T row : rows) {
            switch (statusFn.apply(row)) {
                case PENDING, RETRYING -> pending++;
                case MOVED -> moved++;
                case FAILED -> {
                    failed++;
                    failedRows.add(new BatchStatusResponse.FailedRow(
                            rowNumberFn.apply(row), idFn.apply(row), errorFn.apply(row)));
                }
            }
        }

        return BatchStatusResponse.builder()
                .batchId(batchId)
                .total(rows.size())
                .pending(pending)
                .moved(moved)
                .failed(failed)
                .failedRows(failedRows.isEmpty() ? null : failedRows)
                .build();
    }
}