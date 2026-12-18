package com.agriva.finance.controller;

import com.agriva.finance.model.dto.request.ExpenseRequest;
import com.agriva.finance.model.dto.response.ExpenseResponse;
import com.agriva.finance.model.dto.response.ExpenseStagingResponse;
import com.agriva.finance.model.dto.response.ExpenseStatsResponse;
import com.agriva.finance.model.dto.response.ExpenseSubmissionAck;
import com.agriva.finance.service.ExpenseService;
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
@RequestMapping("/api/v1/expenses")
@RequiredArgsConstructor
public class ExpenseController {

    private static final Set<String> SORTABLE = Set.of("expenseDate", "amountPaid", "createdAt");

    private final ExpenseService expenseService;
    private final FileStorageService fileStorageService;
    private final FinancePaginationValidator paginationValidator;
    private final DisplayCurrencyResolver displayCurrencyResolver;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ResponseEntity<ExpenseSubmissionAck> submit(
            @AuthenticationPrincipal AuthenticatedUser u,
            @Valid @RequestPart("request") ExpenseRequest request,
            @RequestPart(value = "file", required = false) MultipartFile file) {
        if (file != null && !file.isEmpty()) {
            request.setReceipt(fileStorageService.storeFile(file));
        }
        return ResponseEntity.accepted().body(expenseService.submitExpense(
                request, u.farmId(), u.userId(), u.email()));
    }

    @PostMapping(value = "/bulk", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ResponseEntity<BatchUploadResponse> bulkUpload(
            @AuthenticationPrincipal AuthenticatedUser u,
            @RequestPart("file") MultipartFile file) {
        return ResponseEntity.accepted().body(expenseService.bulkUpload(
                file, u.farmId(), u.userId(), u.email()));
    }

    @GetMapping("/bulk/{batchId}")
    public ResponseEntity<BatchStatusResponse> bulkStatus(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID batchId) {
        return ResponseEntity.ok(expenseService.bulkStatus(batchId, u.farmId()));
    }

    @GetMapping
    public ResponseEntity<PageResponse<ExpenseResponse>> list(
            @AuthenticationPrincipal AuthenticatedUser u,
            @RequestParam(required = false) UUID pondId,
            @RequestParam(required = false) String sourceType,
            @RequestParam(required = false) String displayCurrency,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "expenseDate,desc") String sort) {
        String[] parts = sort.split(",");
        Sort.Direction dir = (parts.length > 1 && parts[1].equalsIgnoreCase("asc"))
                ? Sort.Direction.ASC : Sort.Direction.DESC;
        PageRequest pr = paginationValidator.validate(page, size, Sort.by(dir, parts[0]), SORTABLE, parts[0]);
        Currency target = displayCurrencyResolver.resolve(u.userId(), displayCurrency);
        return ResponseEntity.ok(PageResponse.of(expenseService.listExpensesFiltered(
                u.farmId(), pondId, sourceType, pr, target)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ExpenseResponse> getOne(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id,
            @RequestParam(required = false) String displayCurrency) {
        Currency target = displayCurrencyResolver.resolve(u.userId(), displayCurrency);
        return ResponseEntity.ok(expenseService.getExpense(id, u.farmId(), target));
    }

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ExpenseResponse> update(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id,
            @RequestParam(required = false) String displayCurrency,
            @Valid @RequestPart("request") ExpenseRequest request,
            @RequestPart(value = "file", required = false) MultipartFile file) {
        if (file != null && !file.isEmpty()) {
            request.setReceipt(fileStorageService.storeFile(file));
        }
        Currency target = displayCurrencyResolver.resolve(u.userId(), displayCurrency);
        return ResponseEntity.ok(expenseService.updateExpense(id, request, u.farmId(), target));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id) {
        expenseService.deleteExpense(id, u.farmId());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/staging/stats")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<Map<String, Long>> stagingStats(@AuthenticationPrincipal AuthenticatedUser u) {
        return ResponseEntity.ok(expenseService.stagingStats(u.farmId()));
    }

    @GetMapping("/staging")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<PageResponse<ExpenseStagingResponse>> listStaging(
            @AuthenticationPrincipal AuthenticatedUser u,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        PageRequest pr = paginationValidator.validate(
                page, size, Sort.by(Sort.Direction.DESC, "submittedAt"), SORTABLE, "submittedAt");
        return ResponseEntity.ok(PageResponse.of(expenseService.listStaging(u.farmId(), status, pr)));
    }

    @GetMapping("/cursor")
    public ResponseEntity<CursorPageResponse<ExpenseResponse>> listByCursor(
            @AuthenticationPrincipal AuthenticatedUser u,
            @RequestParam(required = false) UUID pondId,
            @RequestParam(required = false) String sourceType,
            @RequestParam(required = false) String cursor,
            @RequestParam(required = false) String displayCurrency,
            @RequestParam(defaultValue = "10") int size) {
        Currency target = displayCurrencyResolver.resolve(u.userId(), displayCurrency);
        return ResponseEntity.ok(expenseService.listExpensesByCursorFiltered(
                u.farmId(), pondId, sourceType, cursor, size, target));
    }

    @GetMapping("/stats")
    public ResponseEntity<ExpenseStatsResponse> getStats(
            @AuthenticationPrincipal AuthenticatedUser u,
            @RequestParam(required = false) String displayCurrency) {
        Currency target = displayCurrencyResolver.resolve(u.userId(), displayCurrency);
        return ResponseEntity.ok(expenseService.getStats(u.farmId(), target));
    }

    @GetMapping("/export")
    public void exportToCsv(
            @AuthenticationPrincipal AuthenticatedUser u,
            @RequestParam(required = false) String displayCurrency,
            HttpServletResponse response) throws IOException {
        Currency target = displayCurrencyResolver.resolve(u.userId(), displayCurrency);
        response.setContentType("text/csv");
        response.setHeader("Content-Disposition", "attachment; filename=\"expenses.csv\"");
        try (PrintWriter writer = response.getWriter()) {
            expenseService.exportToCsv(u.farmId(), writer, target);
        }
    }
}