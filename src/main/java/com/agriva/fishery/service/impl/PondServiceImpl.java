package com.agriva.fishery.service.impl;

import com.agriva.fishery.mapper.PondMapper;
import com.agriva.fishery.model.dto.request.PondRequest;
import com.agriva.fishery.model.dto.request.PondStatusRequest;
import com.agriva.fishery.model.dto.request.PondStockRequest;
import com.agriva.fishery.model.dto.response.FisheryStatsResponse;
import com.agriva.fishery.model.dto.response.PondResponse;
import com.agriva.fishery.model.dto.response.PondStockResponse;
import com.agriva.fishery.model.dto.response.PondSummaryResponse;
import com.agriva.fishery.model.entity.Pond;
import com.agriva.fishery.model.entity.PondStock;
import com.agriva.fishery.repository.MortalityRecordRepository;
import com.agriva.fishery.repository.PondRepository;
import com.agriva.fishery.repository.PondStockRepository;
import com.agriva.fishery.service.PondService;
import com.agriva.fishery.service.PondStockService;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.OptimisticLockException;
import com.agriva.shared.exception.PondNotFoundException;
import com.agriva.shared.exception.StockNotEmptyException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PondServiceImpl implements PondService {

    private final PondRepository pondRepository;
    private final PondStockRepository pondStockRepository;
    private final PondStockService pondStockService;
    private final PondMapper mapper;
    private final MortalityRecordRepository mortalityRepository;

    @Override
    @Transactional
    public PondResponse createPond(PondRequest request, UUID farmId, UUID userId) {
        if (pondRepository.existsByFarmIdAndNameLive(farmId, request.getName())) {
            throw new BusinessException("Pond with this name already exists");
        }
        if (request.getPondType() == null) {
            throw new BusinessException("Pond type is required");
        }

        Pond pond = Pond.builder()
                .farmId(farmId)
                .name(request.getName().trim())
                .pondType(request.getPondType())
                .location(request.getLocation())
                .surfaceAreaM2(request.getSurfaceAreaM2())
                .depthM(request.getDepthM())
                .createdByUserId(userId)
                .active(true)
                .build();

        Pond saved = pondRepository.save(pond);
        log.info("Pond {} created for farm {} (name='{}', type={})",
                saved.getId(), farmId, saved.getName(), saved.getPondType());
        return mapper.toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PondResponse> listPonds(UUID farmId, Pageable pageable) {
        return listPonds(farmId, false, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PondResponse> listPonds(UUID farmId, boolean includeStock, Pageable pageable) {
        Page<Pond> page = pondRepository.findByFarmIdLive(farmId, pageable);
        if (!includeStock || page.isEmpty()) {
            return page.map(mapper::toResponse);
        }

        List<UUID> pondIds = page.getContent().stream().map(Pond::getId).toList();
        Map<UUID, List<PondStock>> stocksByPond = pondStockRepository.findByPondIdIn(pondIds)
                .stream()
                .collect(Collectors.groupingBy(PondStock::getPondId));

        return page.map(p -> mapper.toResponse(p,
                mapper.toStockSummary(stocksByPond.getOrDefault(p.getId(), List.of()))));
    }

    @Override
    @Transactional(readOnly = true)
    public PondResponse getPond(UUID id, UUID farmId) {
        Pond pond = loadPond(id, farmId);
        List<PondStock> stocks = pondStockRepository.findByPondId(id);
        return mapper.toResponse(pond, mapper.toStockSummary(stocks));
    }

    @Override
    @Transactional
    public PondResponse updatePond(UUID id, PondRequest request, UUID farmId) {
        Pond pond = loadPond(id, farmId);

        if (request.getExpectedVersion() != null
                && !request.getExpectedVersion().equals(pond.getVersion())) {
            throw new OptimisticLockException(request.getExpectedVersion(), pond.getVersion());
        }

        String incomingName = request.getName() == null ? "" : request.getName().trim();
        if (!pond.getName().equals(incomingName)
                && pondRepository.existsByFarmIdAndNameLiveExcluding(farmId, incomingName, id)) {
            throw new BusinessException("Pond with this name already exists");
        }

        pond.setName(incomingName);
        if (request.getPondType() != null) {
            pond.setPondType(request.getPondType());
        }
        pond.setLocation(request.getLocation());
        pond.setSurfaceAreaM2(request.getSurfaceAreaM2());
        pond.setDepthM(request.getDepthM());

        Pond saved = pondRepository.save(pond);
        log.info("Pond {} updated for farm {} (type={})", id, farmId, saved.getPondType());
        return mapper.toResponse(saved);
    }

    @Override
    @Transactional
    public void deletePond(UUID id, UUID farmId) {
        Pond pond = loadPond(id, farmId);

        List<PondStock> stocks = pondStockRepository.findByPondId(id);
        long remaining = stocks.stream()
                .mapToLong(s -> s.getQuantity() == null ? 0L : s.getQuantity())
                .sum();
        if (remaining > 0L) {
            throw new StockNotEmptyException(pond.getName(), remaining);
        }

        pond.setDeletedAt(LocalDateTime.now());
        pond.setActive(false);
        pondRepository.save(pond);
        log.info("Pond {} soft-deleted from farm {}", id, farmId);
    }

    @Override
    @Transactional
    public PondResponse setStatus(UUID id, PondStatusRequest request, UUID farmId) {
        Pond pond = loadPond(id, farmId);
        boolean targetActive = Boolean.TRUE.equals(request.getActive());
        if (!targetActive) {
            if (request.getReason() == null || request.getReason().trim().length() < 4) {
                throw new BusinessException(
                        "Reason (4-500 chars) is required when deactivating a pond");
            }
        }
        if (pond.isActive() == targetActive) {
            return mapper.toResponse(pond);
        }
        pond.setActive(targetActive);
        Pond saved = pondRepository.save(pond);
        log.info("Pond {} status changed to active={} (reason={})",
                id, targetActive, request.getReason());
        return mapper.toResponse(saved);
    }

    @Override
    @Deprecated
    @Transactional
    public PondStockResponse addStock(UUID pondId, PondStockRequest request, UUID farmId) {
        return pondStockService.addStock(pondId, request, farmId, null).stock();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PondStockResponse> getStock(UUID pondId, UUID farmId) {
        loadPond(pondId, farmId);
        return pondStockRepository.findByPondId(pondId).stream()
                .map(mapper::toStockResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<PondSummaryResponse> getSummaries(UUID farmId) {
        List<Pond> ponds = pondRepository.findAllByFarmIdAndDeletedAtIsNull(farmId);
        if (ponds.isEmpty()) return Collections.emptyList();

        List<UUID> pondIds = ponds.stream().map(Pond::getId).toList();
        List<PondStock> stocks = pondStockRepository.findByPondIdIn(pondIds);

        Map<UUID, List<PondStock>> stocksByPond = stocks.stream()
                .collect(Collectors.groupingBy(PondStock::getPondId));

        return ponds.stream().map(pond -> {
            List<PondStock> pondStocks =
                    stocksByPond.getOrDefault(pond.getId(), Collections.emptyList());
            return mapper.toPondSummaryResponse(pond.getId(), pondStocks);
        }).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public FisheryStatsResponse getFarmStats(UUID farmId) {
        LocalDate thirtyDaysAgo = LocalDate.now().minusDays(30);

        long mortalityLast30Days = mortalityRepository.sumMortalitySince(farmId, thirtyDaysAgo);
        BigDecimal averageWeightG = pondStockRepository.calculateFarmAverageWeight(farmId);

        return FisheryStatsResponse.builder()
                .mortalityLast30Days(mortalityLast30Days)
                .averageWeightG(averageWeightG)
                .build();
    }

    private Pond loadPond(UUID id, UUID farmId) {
        return pondRepository.findByIdAndFarmIdLive(id, farmId)
                .orElseThrow(() -> new PondNotFoundException("Pond not found with ID: " + id));
    }
}