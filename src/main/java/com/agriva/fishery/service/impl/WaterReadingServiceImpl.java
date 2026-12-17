package com.agriva.fishery.service.impl;

import com.agriva.fishery.mapper.WaterReadingMapper;
import com.agriva.fishery.model.dto.request.WaterReadingRequest;
import com.agriva.fishery.model.dto.response.WaterReadingResponse;
import com.agriva.fishery.model.entity.PondStock;
import com.agriva.fishery.model.entity.WaterReading;
import com.agriva.fishery.repository.PondRepository;
import com.agriva.fishery.repository.PondStockRepository;
import com.agriva.fishery.repository.WaterReadingRepository;
import com.agriva.fishery.service.WaterReadingService;
import com.agriva.fishery.service.WaterStatusEngine;
import com.agriva.fishery.util.PondLoader;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class WaterReadingServiceImpl implements WaterReadingService {

    private final PondRepository pondRepository;
    private final PondStockRepository stockRepository;
    private final WaterReadingRepository readingRepository;
    private final WaterStatusEngine statusEngine;
    private final WaterReadingMapper mapper;

    @Override
    @Transactional
    public WaterReadingResponse record(UUID pondId, WaterReadingRequest req,
                                       UUID farmId, UUID userId) {
        PondLoader.load(pondRepository, pondId, farmId);

        if (req.getMeasuredAt().isAfter(LocalDateTime.now())) {
            throw new BusinessException("Measurement time cannot be in the future");
        }

        WaterReading reading = WaterReading.builder()
                .farmId(farmId).pondId(pondId)
                .measuredAt(req.getMeasuredAt())
                .session(req.getSession())
                .source(req.getSource())
                .temperatureC(req.getTemperatureC())
                .dissolvedOxygenMgL(req.getDissolvedOxygenMgL())
                .ph(req.getPh())
                .ammoniaMgL(req.getAmmoniaMgL())
                .nitriteMgL(req.getNitriteMgL())
                .nitrateMgL(req.getNitrateMgL())
                .alkalinityMgL(req.getAlkalinityMgL())
                .hardnessMgL(req.getHardnessMgL())
                .salinityPpt(req.getSalinityPpt())
                .turbidityNtu(req.getTurbidityNtu())
                .notes(req.getNotes())
                .createdByUserId(userId)
                .build();

        String species = "TILAPIA";
        String stage = "ALL";
        List<PondStock> stocks = stockRepository.findByPondId(pondId);
        if (!stocks.isEmpty()) {
            PondStock dominant = stocks.get(0);
            species = dominant.getSpecies() != null ? dominant.getSpecies() : "TILAPIA";
            stage = dominant.getStage() != null ? dominant.getStage() : "ALL";
        }

        reading.setStatus(statusEngine.computeStatus(farmId, species, stage, reading));
        WaterReading saved = readingRepository.save(reading);
        return mapper.toResponse(saved,
                statusEngine.computePerParameter(farmId, species, stage, saved));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<WaterReadingResponse> list(UUID pondId, UUID farmId,
                                           LocalDateTime from, LocalDateTime to,
                                           Pageable pageable) {
        PondLoader.load(pondRepository, pondId, farmId);

        Page<WaterReading> page;
        if (from != null && to != null) {
            page = readingRepository.findForPondBetween(pondId, from, to, pageable);
        } else if (from != null) {
            page = readingRepository.findForPondFrom(pondId, from, pageable);
        } else if (to != null) {
            page = readingRepository.findForPondTo(pondId, to, pageable);
        } else {
            page = readingRepository.findForPond(pondId, pageable);
        }
        return page.map(mapper::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public WaterReadingResponse latest(UUID pondId, UUID farmId) {
        PondLoader.load(pondRepository, pondId, farmId);
        List<WaterReading> latest = readingRepository
                .findLatestForPond(pondId, PageRequest.of(0, 1));
        if (latest.isEmpty()) return null;
        return mapper.toResponse(latest.getFirst());
    }

    @Override
    @Transactional
    public void voidReading(UUID pondId, UUID readingId, String reason,
                            UUID farmId, UUID userId) {
        WaterReading r = readingRepository.findByIdAndFarmId(readingId, farmId)
                .filter(x -> x.getPondId().equals(pondId))
                .orElseThrow(() -> new ResourceNotFoundException("Reading not found: " + readingId));
        if (r.getVoidedAt() != null) throw new BusinessException("Reading already voided");
        if (reason == null || reason.trim().length() < 4) {
            throw new BusinessException("Void reason must be 4+ chars");
        }
        r.setVoidedAt(LocalDateTime.now());
        r.setVoidReason(reason.trim());
        readingRepository.save(r);
    }
}