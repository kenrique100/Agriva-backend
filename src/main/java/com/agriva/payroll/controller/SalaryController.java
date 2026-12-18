package com.agriva.payroll.controller;

import com.agriva.payroll.model.dto.requests.SalaryPaymentRequest;
import com.agriva.payroll.model.dto.response.SalaryBulkUploadResponse;
import com.agriva.payroll.model.dto.response.SalaryPaymentResponse;
import com.agriva.payroll.model.dto.response.SalaryReceiptResponse;
import com.agriva.payroll.model.dto.response.StagedSalaryResponse;
import com.agriva.payroll.service.SalaryService;
import com.agriva.personnel.service.PersonnelService;
import com.agriva.shared.currency.DisplayCurrencyResolver;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.PersonnelAccessDeniedException;
import com.agriva.shared.models.dto.PageResponse;
import com.agriva.shared.models.enums.Currency;
import com.agriva.shared.security.AuthenticatedUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/salaries")
@RequiredArgsConstructor
@Validated
public class SalaryController {

    private static final int MAX_PAGE_SIZE = 100;

    private final SalaryService salaryService;
    private final PersonnelService personnelService;
    private final DisplayCurrencyResolver currencyResolver;

    private static int safePage(int page) { return Math.max(page, 0); }
    private static int safeSize(int size) { return Math.clamp(size, 1, MAX_PAGE_SIZE); }

    private UUID resolveOwnPersonnelId(AuthenticatedUser u) {
        var own = personnelService.getOwnProfile(u.userId());
        if (own == null || own.getPersonnel() == null) {
            throw new BusinessException("No personnel profile linked to this account");
        }
        return own.getPersonnel().getId();
    }

    private void assertCanReadSalary(AuthenticatedUser u, UUID salaryPersonnelId) {
        if (u.isMasterOrAdmin()) return;
        UUID own = resolveOwnPersonnelId(u);
        if (!own.equals(salaryPersonnelId)) {
            throw new PersonnelAccessDeniedException(
                    "You can only view your own salary records");
        }
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<SalaryPaymentResponse> create(
            @AuthenticationPrincipal AuthenticatedUser u,
            @RequestParam(required = false) String displayCurrency,
            @Valid @RequestBody SalaryPaymentRequest request) {
        Currency target = currencyResolver.resolve(u.userId(), displayCurrency);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(salaryService.create(request, u.farmId(), u.userId(), target));
    }

    @PostMapping(value = "/bulk", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<SalaryBulkUploadResponse> bulkUpload(
            @AuthenticationPrincipal AuthenticatedUser u,
            @RequestPart("file") MultipartFile file) {
        return ResponseEntity.accepted().body(salaryService.bulkUpload(
                file, u.farmId(), u.userId(), u.email()));
    }

    @GetMapping
    public ResponseEntity<PageResponse<SalaryPaymentResponse>> list(
            @AuthenticationPrincipal AuthenticatedUser u,
            @RequestParam(required = false) UUID personnelId,
            @RequestParam(required = false) String displayCurrency,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(MAX_PAGE_SIZE) int size) {

        Currency target = currencyResolver.resolve(u.userId(), displayCurrency);
        UUID filter = personnelId;
        if (!u.isMasterOrAdmin()) {
            filter = resolveOwnPersonnelId(u);
        }
        PageRequest pageRequest = PageRequest.of(
                safePage(page), safeSize(size),
                Sort.by(Sort.Direction.DESC, "paymentDate"));
        return ResponseEntity.ok(PageResponse.of(
                salaryService.list(u.farmId(), filter, pageRequest, target)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<SalaryPaymentResponse> get(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id,
            @RequestParam(required = false) String displayCurrency) {
        Currency target = currencyResolver.resolve(u.userId(), displayCurrency);
        SalaryPaymentResponse resp = salaryService.get(id, u.farmId(), target);
        assertCanReadSalary(u, resp.getPersonnelId());
        return ResponseEntity.ok(resp);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id) {
        salaryService.delete(id, u.farmId());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/receipt")
    public ResponseEntity<SalaryReceiptResponse> receipt(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id,
            @RequestParam(required = false) String displayCurrency) {
        Currency target = currencyResolver.resolve(u.userId(), displayCurrency);
        SalaryPaymentResponse summary = salaryService.get(id, u.farmId(), target);
        assertCanReadSalary(u, summary.getPersonnelId());
        return ResponseEntity.ok(salaryService.getReceipt(id, u.farmId(), target));
    }

    @GetMapping("/{id}/receipt/pdf")
    public ResponseEntity<byte[]> receiptPdf(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id,
            @RequestParam(defaultValue = "false") boolean preview,
            @RequestParam(required = false) String displayCurrency) {
        Currency target = currencyResolver.resolve(u.userId(), displayCurrency);
        SalaryPaymentResponse summary = salaryService.get(id, u.farmId(), target);
        assertCanReadSalary(u, summary.getPersonnelId());

        byte[] pdf = salaryService.getReceiptPdf(id, u.farmId(), target);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        String filename = "salary_receipt_" + id + ".pdf";
        headers.setContentDisposition(preview
                ? ContentDisposition.inline().filename(filename).build()
                : ContentDisposition.attachment().filename(filename).build());
        headers.setCacheControl("no-store, must-revalidate");
        return new ResponseEntity<>(pdf, headers, HttpStatus.OK);
    }

    @GetMapping("/staging")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<PageResponse<StagedSalaryResponse>> listStaging(
            @AuthenticationPrincipal AuthenticatedUser u,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(MAX_PAGE_SIZE) int size) {
        return ResponseEntity.ok(PageResponse.of(salaryService.listStaging(
                u.farmId(), status,
                PageRequest.of(safePage(page), safeSize(size),
                        Sort.by(Sort.Direction.DESC, "submittedAt")))));
    }

    @GetMapping("/staging/stats")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<Map<String, Long>> stagingStats(@AuthenticationPrincipal AuthenticatedUser u) {
        return ResponseEntity.ok(salaryService.stagingStats(u.farmId()));
    }
}