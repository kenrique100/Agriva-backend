package com.agriva.finance.controller;

import com.agriva.finance.model.dto.request.IncomeRequest;
import com.agriva.finance.model.dto.response.IncomeResponse;
import com.agriva.finance.model.dto.response.IncomeStagingResponse;
import com.agriva.finance.model.dto.response.IncomeStatsResponse;
import com.agriva.finance.model.dto.response.IncomeSubmissionAck;
import com.agriva.finance.service.IncomeService;
import com.agriva.finance.utils.FinancePaginationValidator;
import com.agriva.file.service.FileStorageService;
import com.agriva.shared.currency.DisplayCurrencyResolver;
import com.agriva.shared.models.dto.BatchStatusResponse;
import com.agriva.shared.models.dto.BatchUploadResponse;
import com.agriva.shared.models.dto.CursorPageResponse;
import com.agriva.shared.models.dto.PageResponse;
import com.agriva.shared.models.enums.Currency;
import com.agriva.shared.security.AuthenticatedUser;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.PrintWriter;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/incomes")
@RequiredArgsConstructor
public class IncomeController {

    private static final Set<String> SORTABLE = Set.of("incomeDate", "amountReceived", "createdAt");

    private final IncomeService incomeService;
    private final FileStorageService fileStorageService;
    private final FinancePaginationValidator paginationValidator;
    private final DisplayCurrencyResolver displayCurrencyResolver;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ResponseEntity<IncomeSubmissionAck> submit(
            @AuthenticationPrincipal AuthenticatedUser u,
            @Valid @RequestPart("request") IncomeRequest request,
            @RequestPart(value = "file", required = false) MultipartFile file) {
        if (file != null && !file.isEmpty()) {
            request.setReceipt(fileStorageService.storeFile(file));
        }
        return ResponseEntity.accepted().body(incomeService.submitIncome(
                request, u.farmId(), u.userId(), u.email()));
    }

    @PostMapping(value = "/bulk", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ResponseEntity<BatchUploadResponse> bulkUpload(
            @AuthenticationPrincipal AuthenticatedUser u,
            @RequestPart("file") MultipartFile file) {
        return ResponseEntity.accepted().body(incomeService.bulkUpload(
                file, u.farmId(), u.userId(), u.email()));
    }

    @GetMapping("/bulk/{batchId}")
    public ResponseEntity<BatchStatusResponse> bulkStatus(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID batchId) {
        return ResponseEntity.ok(incomeService.bulkStatus(batchId, u.farmId()));
    }

    @GetMapping
    public ResponseEntity<PageResponse<IncomeResponse>> list(
            @AuthenticationPrincipal AuthenticatedUser u,
            @RequestParam(required = false) UUID pondId,
            @RequestParam(required = false) String sourceType,
            @RequestParam(required = false) String displayCurrency,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "incomeDate,desc") String sort) {
        String[] parts = sort.split(",");
        Sort.Direction dir = (parts.length > 1 && parts[1].equalsIgnoreCase("asc"))
                ? Sort.Direction.ASC : Sort.Direction.DESC;
        PageRequest pr = paginationValidator.validate(page, size, Sort.by(dir, parts[0]), SORTABLE, parts[0]);
        Currency target = displayCurrencyResolver.resolve(u.userId(), displayCurrency);
        return ResponseEntity.ok(PageResponse.of(incomeService.listIncomeFiltered(
                u.farmId(), pondId, sourceType, pr, target)));
    }

    @GetMapping("/cursor")
    public ResponseEntity<CursorPageResponse<IncomeResponse>> listByCursor(
            @AuthenticationPrincipal AuthenticatedUser u,
            @RequestParam(required = false) UUID pondId,
            @RequestParam(required = false) String sourceType,
            @RequestParam(required = false) String cursor,
            @RequestParam(required = false) String displayCurrency,
            @RequestParam(defaultValue = "10") int size) {
        Currency target = displayCurrencyResolver.resolve(u.userId(), displayCurrency);
        return ResponseEntity.ok(incomeService.listIncomeByCursorFiltered(
                u.farmId(), pondId, sourceType, cursor, size, target));
    }

    @GetMapping("/{id}")
    public ResponseEntity<IncomeResponse> getOne(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id,
            @RequestParam(required = false) String displayCurrency) {
        Currency target = displayCurrencyResolver.resolve(u.userId(), displayCurrency);
        return ResponseEntity.ok(incomeService.getIncome(id, u.farmId(), target));
    }

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<IncomeResponse> update(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id,
            @RequestParam(required = false) String displayCurrency,
            @Valid @RequestPart("request") IncomeRequest request,
            @RequestPart(value = "file", required = false) MultipartFile file) {
        if (file != null && !file.isEmpty()) {
            request.setReceipt(fileStorageService.storeFile(file));
        }
        Currency target = displayCurrencyResolver.resolve(u.userId(), displayCurrency);
        return ResponseEntity.ok(incomeService.updateIncome(id, request, u.farmId(), target));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id) {
        incomeService.deleteIncome(id, u.farmId());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/staging/stats")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<Map<String, Long>> stagingStats(
            @AuthenticationPrincipal AuthenticatedUser u) {
        return ResponseEntity.ok(incomeService.stagingStats(u.farmId()));
    }

    @GetMapping("/staging")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<PageResponse<IncomeStagingResponse>> listStaging(
            @AuthenticationPrincipal AuthenticatedUser u,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        PageRequest pr = paginationValidator.validate(
                page, size, Sort.by(Sort.Direction.DESC, "submittedAt"), SORTABLE, "submittedAt");
        return ResponseEntity.ok(PageResponse.of(incomeService.listStaging(u.farmId(), status, pr)));
    }

    @GetMapping("/stats")
    public ResponseEntity<IncomeStatsResponse> getStats(
            @AuthenticationPrincipal AuthenticatedUser u,
            @RequestParam(required = false) String displayCurrency) {
        Currency target = displayCurrencyResolver.resolve(u.userId(), displayCurrency);
        return ResponseEntity.ok(incomeService.getStats(u.farmId(), target));
    }

    @GetMapping("/export")
    public void exportToCsv(
            @AuthenticationPrincipal AuthenticatedUser u,
            @RequestParam(required = false) String displayCurrency,
            HttpServletResponse response) throws IOException {
        Currency target = displayCurrencyResolver.resolve(u.userId(), displayCurrency);
        response.setContentType("text/csv");
        response.setHeader("Content-Disposition", "attachment; filename=\"incomes.csv\"");
        try (PrintWriter writer = response.getWriter()) {
            incomeService.exportToCsv(u.farmId(), writer, target);
        }
    }
}