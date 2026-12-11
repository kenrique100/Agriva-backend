package com.agriva.farming.services.impl;

import com.agriva.farming.mapper.FarmMapper;
import com.agriva.farming.model.dto.response.FarmDetailsResponse;
import com.agriva.farming.model.dto.response.FarmListResponse;
import com.agriva.farming.model.entity.Farm;
import com.agriva.farming.repository.FarmRepository;
import com.agriva.farming.services.FarmService;
import com.agriva.finance.api.FarmFinancialSummaryPort;
import com.agriva.identity.repository.AuthRepository;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.models.ref.UserRef;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FarmServiceImpl implements FarmService {

    private final FarmRepository farmRepository;
    private final AuthRepository authRepository;
    private final FarmMapper farmMapper;
    private final ObjectProvider<FarmFinancialSummaryPort> summaryPortProvider;

    @Override
    @Transactional
    public UUID createFarm(String name) {
        if (farmRepository.existsByNameLive(name)) {
            throw new BusinessException("Farm name already taken");
        }
        Farm farm = farmRepository.save(Farm.builder().name(name).masterId(null).build());
        return farm.getId();
    }

    @Override
    @Transactional
    public void assignMaster(UUID farmId, UUID masterId) {
        Farm farm = farmRepository.findByIdLive(farmId)
                .orElseThrow(() -> new BusinessException("Farm not found: " + farmId));
        farm.setMasterId(masterId);
        farmRepository.save(farm);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<String> getFarmName(UUID farmId) {
        return farmRepository.findByIdLive(farmId).map(Farm::getName);
    }

    @Override
    @Transactional(readOnly = true)
    public FarmDetailsResponse getFarmDetails(UUID farmId) {
        Farm farm = farmRepository.findByIdLive(farmId)
                .orElseThrow(() -> new BusinessException("Farm not found with ID: " + farmId));
        return buildDetails(farm);
    }

    @Override
    @Transactional(readOnly = true)
    public FarmListResponse getAllFarmDetails() {
        List<FarmDetailsResponse> details = new ArrayList<>();
        for (Farm f : farmRepository.findAllLive()) {
            details.add(buildDetails(f));
        }
        return farmMapper.toList(details);
    }

    @Override
    @Transactional
    public void softDeleteFarm(UUID farmId) {
        Farm farm = farmRepository.findByIdLive(farmId)
                .orElseThrow(() -> new BusinessException("Farm not found with ID: " + farmId));
        farm.setDeletedAt(LocalDateTime.now());
        farmRepository.save(farm);
    }

    private FarmDetailsResponse buildDetails(Farm farm) {
        UUID farmId = farm.getId();
        List<UserRef> refs = authRepository.findByFarmIdLive(farmId).stream()
                .map(u -> new UserRef(
                        u.getId(), u.getEmail(), u.getUsername(), u.getRole(),
                        u.getFarmId(), u.getCreatedAt(), u.getUpdatedAt()))
                .toList();

        FarmFinancialSummaryPort port = summaryPortProvider.getIfAvailable();
        FarmMapper.FarmTotals totals;
        Map<UUID, FarmMapper.UserActivity> activityByUser = new HashMap<>();

        if (port != null) {
            FarmFinancialSummaryPort.FarmTotals t = port.getFarmTotals(farmId);
            totals = new FarmMapper.FarmTotals(
                    t.incomeCount(), t.expenseCount(), t.investmentCount(), t.transactionCount(),
                    t.incomeSum(), t.expenseSum(), t.investmentSum());
            port.getUserActivity(farmId).forEach((userId, a) ->
                    activityByUser.put(userId, new FarmMapper.UserActivity(
                            a.incomeCount(), a.expenseCount(), a.investmentCount(),
                            a.incomeSum(), a.expenseSum(), a.investmentSum())));
        } else {
            totals = new FarmMapper.FarmTotals(0, 0, 0, 0,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        }

        return farmMapper.toDetails(farm, refs, totals, activityByUser);
    }
}