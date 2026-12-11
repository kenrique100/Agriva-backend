package com.agriva.finance.service.impl;

import com.agriva.finance.events.InvestmentActivatedEvent;
import com.agriva.finance.mapper.InvestmentMapper;
import com.agriva.finance.model.dto.request.InvestmentRequest;
import com.agriva.finance.model.dto.response.InvestmentResponse;
import com.agriva.finance.model.entity.Investment;
import com.agriva.finance.repository.InvestmentRepository;
import com.agriva.finance.service.InvestmentService;
import com.agriva.identity.port.FinanceUserLookupPort;
import com.agriva.shared.exception.InvestmentNotFoundException;
import com.agriva.shared.models.enums.Currency;
import com.agriva.shared.models.ref.UserRef;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class InvestmentServiceImpl implements InvestmentService {

    private final InvestmentRepository investmentRepo;
    private final FinanceUserLookupPort userLookupPort;
    private final InvestmentMapper mapper;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public InvestmentResponse createInvestment(InvestmentRequest request, UUID farmId, UUID userId) {
        Investment investment = Investment.builder()
                .farmId(farmId)
                .transactionId(request.getTransactionId())
                .amount(request.getAmount())
                .currency(request.getCurrency() == null ? Currency.USD : request.getCurrency())
                .investorName(request.getInvestorName())
                .type(request.getType())
                .description(request.getDescription())
                .investmentDate(request.getInvestmentDate())
                .createdByUserId(userId)
                .active(false)
                .build();

        Investment saved = investmentRepo.saveAndFlush(investment);
        if (request.isActivate()) {
            saved = doActivate(saved);
        }

        log.info("Investment {} created for farm {} (active={})",
                saved.getId(), farmId, saved.isActive());
        return toResponseWithSpend(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<InvestmentResponse> listInvestments(UUID farmId, Pageable pageable) {
        Page<Investment> page = investmentRepo.findByFarmIdLive(farmId, pageable);
        Map<UUID, UserRef> users = userLookupPort.findUsers(
                page.getContent().stream()
                        .map(Investment::getCreatedByUserId)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toSet()));

        List<UUID> ids = page.getContent().stream().map(Investment::getId).toList();
        Map<UUID, BigDecimal> spentById = new HashMap<>();
        if (!ids.isEmpty()) {
            for (Object[] r : investmentRepo.sumExpensesByInvestmentIdIn(ids)) {
                spentById.put((UUID) r[0], (BigDecimal) r[1]);
            }
        }

        return page.map(inv -> mapper.toResponse(
                inv, users, spentById.getOrDefault(inv.getId(), BigDecimal.ZERO)));
    }

    @Override
    @Transactional(readOnly = true)
    public InvestmentResponse getInvestment(UUID id, UUID farmId) {
        Investment inv = investmentRepo.findByIdAndFarmIdLive(id, farmId)
                .orElseThrow(() -> new InvestmentNotFoundException("Investment not found with ID: " + id));
        return toResponseWithSpend(inv);
    }

    @Override
    @Transactional(readOnly = true)
    public InvestmentResponse getActive(UUID farmId) {
        return investmentRepo.findFirstByFarmIdAndActiveTrue(farmId)
                .map(this::toResponseWithSpend)
                .orElse(null);
    }

    @Override
    @Transactional
    public InvestmentResponse updateInvestment(UUID id, InvestmentRequest request, UUID farmId) {
        Investment investment = investmentRepo.findByIdAndFarmIdLive(id, farmId)
                .orElseThrow(() -> new InvestmentNotFoundException("Investment not found with ID: " + id));

        BigDecimal spent = investmentRepo.sumExpensesByInvestmentIdOrZero(id);
        if (request.getAmount().compareTo(spent) < 0) {
            throw new IllegalArgumentException(
                    "Cannot reduce investment below already-spent amount of " + spent.toPlainString());
        }
        Currency newCurrency = request.getCurrency() == null ? Currency.USD : request.getCurrency();
        if (investment.getCurrency() != newCurrency && spent.signum() > 0) {
            throw new IllegalArgumentException(
                    "Cannot change currency of investment with linked expenses");
        }

        investment.setAmount(request.getAmount());
        investment.setTransactionId(request.getTransactionId());
        investment.setCurrency(newCurrency);
        investment.setInvestorName(request.getInvestorName());
        investment.setType(request.getType());
        investment.setDescription(request.getDescription());
        investment.setInvestmentDate(request.getInvestmentDate());

        Investment saved = investmentRepo.saveAndFlush(investment);
        if (request.isActivate() && !saved.isActive()) {
            saved = doActivate(saved);
        }

        log.info("Investment {} updated for farm {}", id, farmId);
        return toResponseWithSpend(saved);
    }

    @Override
    @Transactional
    public void deleteInvestment(UUID id, UUID farmId) {
        Investment investment = investmentRepo.findByIdAndFarmIdLive(id, farmId)
                .orElseThrow(() -> new InvestmentNotFoundException("Investment not found with ID: " + id));

        BigDecimal spent = investmentRepo.sumExpensesByInvestmentIdOrZero(id);
        if (spent.compareTo(BigDecimal.ZERO) > 0) {
            throw new IllegalArgumentException(
                    "Cannot delete investment with linked expenses. Spent: " + spent.toPlainString());
        }

        investment.markDeleted(LocalDateTime.now());
        investmentRepo.save(investment);
        log.info("Soft-deleted investment {} from farm {}", id, farmId);
    }

    @Override
    @Transactional
    public InvestmentResponse activate(UUID id, UUID farmId) {
        Investment investment = investmentRepo.findByIdAndFarmIdLive(id, farmId)
                .orElseThrow(() -> new InvestmentNotFoundException("Investment not found with ID: " + id));
        return toResponseWithSpend(doActivate(investment));
    }

    @Override
    @Transactional
    public InvestmentResponse deactivate(UUID id, UUID farmId) {
        Investment investment = investmentRepo.findByIdAndFarmIdLive(id, farmId)
                .orElseThrow(() -> new InvestmentNotFoundException("Investment not found with ID: " + id));
        if (investment.isActive()) {
            investment.deactivate();
            investmentRepo.saveAndFlush(investment);
            log.info("Investment {} deactivated for farm {}", id, farmId);
        }
        return toResponseWithSpend(investment);
    }

    private Investment doActivate(Investment target) {
        if (target.isActive()) return target;

        investmentRepo.findActiveForUpdate(target.getFarmId()).ifPresent(current -> {
            current.deactivate();
            investmentRepo.saveAndFlush(current);
        });

        target.activate(LocalDateTime.now());
        Investment saved = investmentRepo.saveAndFlush(target);

        eventPublisher.publishEvent(new InvestmentActivatedEvent(saved.getFarmId(), saved.getId()));
        log.info("Investment {} is now active for farm {}", saved.getId(), saved.getFarmId());
        return saved;
    }

    private InvestmentResponse toResponseWithSpend(Investment inv) {
        BigDecimal spent = investmentRepo.sumExpensesByInvestmentIdOrZero(inv.getId());
        Map<UUID, UserRef> users = userLookupPort.findUsers(
                inv.getCreatedByUserId() == null
                        ? Set.of()
                        : Set.of(inv.getCreatedByUserId()));
        return mapper.toResponse(inv, users, spent);
    }
}