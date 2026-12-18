package com.agriva.finance.controller;

import com.agriva.finance.model.dto.request.InvestmentRequest;
import com.agriva.finance.model.dto.response.InvestmentResponse;
import com.agriva.finance.service.InvestmentService;
import com.agriva.finance.utils.FinancePaginationValidator;
import com.agriva.shared.currency.DisplayCurrencyResolver;
import com.agriva.shared.models.dto.PageResponse;
import com.agriva.shared.models.enums.Currency;
import com.agriva.shared.security.AuthenticatedUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/investments")
@RequiredArgsConstructor
public class InvestmentController {

    private static final Set<String> SORTABLE = Set.of("investmentDate", "amount", "createdAt");

    private final InvestmentService investmentService;
    private final FinancePaginationValidator paginationValidator;
    private final DisplayCurrencyResolver displayCurrencyResolver;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<InvestmentResponse> create(
            @AuthenticationPrincipal AuthenticatedUser u,
            @Valid @RequestBody InvestmentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(investmentService.createInvestment(request, u.farmId(), u.userId()));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<PageResponse<InvestmentResponse>> list(
            @AuthenticationPrincipal AuthenticatedUser u,
            @RequestParam(required = false) String displayCurrency,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "investmentDate,desc") String sort) {
        String[] parts = sort.split(",");
        Sort.Direction dir = (parts.length > 1 && parts[1].equalsIgnoreCase("asc"))
                ? Sort.Direction.ASC : Sort.Direction.DESC;
        PageRequest pr = paginationValidator.validate(page, size, Sort.by(dir, parts[0]), SORTABLE, parts[0]);
        Currency target = displayCurrencyResolver.resolve(u.userId(), displayCurrency);
        return ResponseEntity.ok(PageResponse.of(investmentService.listInvestments(u.farmId(), pr, target)));
    }

    @GetMapping("/active")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<InvestmentResponse> getActive(
            @AuthenticationPrincipal AuthenticatedUser u,
            @RequestParam(required = false) String displayCurrency) {
        Currency target = displayCurrencyResolver.resolve(u.userId(), displayCurrency);
        InvestmentResponse active = investmentService.getActive(u.farmId(), target);
        return active == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(active);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<InvestmentResponse> getOne(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id,
            @RequestParam(required = false) String displayCurrency) {
        Currency target = displayCurrencyResolver.resolve(u.userId(), displayCurrency);
        return ResponseEntity.ok(investmentService.getInvestment(id, u.farmId(), target));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<InvestmentResponse> update(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id,
            @RequestParam(required = false) String displayCurrency,
            @Valid @RequestBody InvestmentRequest request) {
        Currency target = displayCurrencyResolver.resolve(u.userId(), displayCurrency);
        return ResponseEntity.ok(investmentService.updateInvestment(id, request, u.farmId(), target));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id) {
        investmentService.deleteInvestment(id, u.farmId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<InvestmentResponse> activate(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id) {
        return ResponseEntity.ok(investmentService.activate(id, u.farmId()));
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasAnyRole('MASTER','ADMIN')")
    public ResponseEntity<InvestmentResponse> deactivate(
            @AuthenticationPrincipal AuthenticatedUser u,
            @PathVariable UUID id) {
        return ResponseEntity.ok(investmentService.deactivate(id, u.farmId()));
    }
}