package com.agriva.finance.controller;

import com.agriva.finance.model.dto.request.TransactionRequest;
import com.agriva.finance.model.dto.response.TransactionResponse;
import com.agriva.finance.model.dto.response.TransactionSummaryResponse;
import com.agriva.finance.service.TransactionService;
import com.agriva.finance.utils.FinancePaginationValidator;
import com.agriva.shared.currency.DisplayCurrencyResolver;
import com.agriva.shared.models.dto.PageResponse;
import com.agriva.shared.models.enums.Currency;
import com.agriva.shared.security.AuthenticatedUser;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.io.PrintWriter;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/transactions")
@RequiredArgsConstructor
public class TransactionController {

    private static final Set<String> SORTABLE = Set.of("occurredAt", "createdAt");

    private final TransactionService transactionService;
    private final FinancePaginationValidator paginationValidator;
    private final DisplayCurrencyResolver displayCurrencyResolver;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<TransactionResponse> create(
            @AuthenticationPrincipal AuthenticatedUser u,
            @Valid @RequestBody TransactionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(transactionService.create(request, u.farmId(), u.userId()));
    }

    @GetMapping
    public ResponseEntity<PageResponse<TransactionResponse>> list(
            @AuthenticationPrincipal AuthenticatedUser u,
            @RequestParam(required = false) String displayCurrency,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        PageRequest pr = paginationValidator.validate(
                page, size, Sort.by(Sort.Direction.DESC, "occurredAt"), SORTABLE, "occurredAt");
        Currency target = displayCurrencyResolver.resolve(u.userId(), displayCurrency);
        return ResponseEntity.ok(PageResponse.of(transactionService.list(u.farmId(), pr, target)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<TransactionResponse> getOne(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id,
            @RequestParam(required = false) String displayCurrency) {
        Currency target = displayCurrencyResolver.resolve(u.userId(), displayCurrency);
        return ResponseEntity.ok(transactionService.get(id, u.farmId(), target));
    }

    @PutMapping("/{id}")
    public ResponseEntity<TransactionResponse> update(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id,
            @RequestParam(required = false) String displayCurrency,
            @Valid @RequestBody TransactionRequest request) {
        Currency target = displayCurrencyResolver.resolve(u.userId(), displayCurrency);
        return ResponseEntity.ok(transactionService.update(id, request, u.farmId(), target));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id) {
        transactionService.delete(id, u.farmId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/post")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<TransactionResponse> post(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id) {
        return ResponseEntity.ok(transactionService.post(id, u.farmId()));
    }

    @PostMapping("/{id}/void")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<TransactionResponse> voidTransaction(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id) {
        return ResponseEntity.ok(transactionService.voidTransaction(id, u.farmId()));
    }

    @GetMapping("/{id}/summary")
    public ResponseEntity<TransactionSummaryResponse> summary(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id,
            @RequestParam(required = false) String displayCurrency) {
        Currency target = displayCurrencyResolver.resolve(u.userId(), displayCurrency);
        return ResponseEntity.ok(transactionService.summary(id, u.farmId(), target));
    }

    @GetMapping("/stats")
    public ResponseEntity<Map<String, Long>> getStats(@AuthenticationPrincipal AuthenticatedUser u) {
        return ResponseEntity.ok(transactionService.getStats(u.farmId()));
    }

    @GetMapping("/export")
    public void exportToCsv(
            @AuthenticationPrincipal AuthenticatedUser u,
            @RequestParam(required = false) String displayCurrency,
            HttpServletResponse response) throws IOException {
        Currency target = displayCurrencyResolver.resolve(u.userId(), displayCurrency);
        response.setContentType("text/csv");
        response.setHeader("Content-Disposition", "attachment; filename=\"transactions.csv\"");
        try (PrintWriter writer = response.getWriter()) {
            transactionService.exportToCsv(u.farmId(), writer, target);
        }
    }

    @PostMapping("/backfill/from-income")
    public ResponseEntity<Map<String, Object>> backfillFromIncome(
            @AuthenticationPrincipal AuthenticatedUser u) {
        int created = transactionService.backfillFromIncome(u.farmId(), u.userId());
        return ResponseEntity.ok(Map.of(
                "farmId", u.farmId(),
                "transactionsCreated", created
        ));
    }
}