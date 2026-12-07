package com.agriva.fishery.service.impl;

import com.agriva.fishery.model.dto.request.WaterReadingRequest;
import com.agriva.fishery.model.dto.response.WaterReadingResponse;
import com.agriva.fishery.model.entity.PondStock;
import com.agriva.fishery.model.entity.WaterReading;
import com.agriva.fishery.model.enums.WaterStatus;
import com.agriva.fishery.repository.PondRepository;
import com.agriva.fishery.repository.PondStockRepository;
import com.agriva.fishery.repository.WaterReadingRepository;
import com.agriva.fishery.service.WaterReadingService;
import com.agriva.fishery.service.WaterStatusEngine;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.PondNotFoundException;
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
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class WaterReadingServiceImpl implements WaterReadingService {

    private final PondRepository pondRepository;
    private final PondStockRepository stockRepository;
    private final WaterReadingRepository readingRepository;
    private final WaterStatusEngine statusEngine;

    @Override
    @Transactional
    public WaterReadingResponse record(UUID pondId, WaterReadingRequest req, UUID farmId, UUID userId) {
        pondRepository.findByIdAndFarmIdLive(pondId, farmId)
                .orElseThrow(() -> new PondNotFoundException("Pond not found: " + pondId));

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

        // Determine dominant species/stage from stock for threshold lookup
        String species = "TILAPIA"; String stage = "ALL";
        List<PondStock> stocks = stockRepository.findByPondId(pondId);
        if (!stocks.isEmpty()) {
            PondStock dominant = stocks.get(0);
            species = dominant.getSpecies() != null ? dominant.getSpecies() : "TILAPIA";
            stage = dominant.getStage() != null ? dominant.getStage() : "ALL";
        }

        reading.setStatus(statusEngine.computeStatus(farmId, species, stage, reading));
        WaterReading saved = readingRepository.save(reading);
        return toResponse(saved, statusEngine.computePerParameter(farmId, species, stage, saved));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<WaterReadingResponse> list(UUID pondId, UUID farmId, LocalDateTime from, LocalDateTime to, Pageable pageable) {
        pondRepository.findByIdAndFarmIdLive(pondId, farmId)
                .orElseThrow(() -> new PondNotFoundException("Pond not found: " + pondId));
        return readingRepository.findForPond(pondId, from, to, pageable).map(this::toResponseBasic);
    }

    @Override
    @Transactional(readOnly = true)
    public WaterReadingResponse latest(UUID pondId, UUID farmId) {
        pondRepository.findByIdAndFarmIdLive(pondId, farmId)
                .orElseThrow(() -> new PondNotFoundException("Pond not found: " + pondId));
        List<WaterReading> latest = readingRepository.findLatestForPond(pondId, PageRequest.of(0, 1));
        if (latest.isEmpty()) return null;

        return toResponseBasic(latest.getFirst());
    }

    @Override
    @Transactional
    public void voidReading(UUID pondId, UUID readingId, String reason, UUID farmId, UUID userId) {
        WaterReading r = readingRepository.findByIdAndFarmId(readingId, farmId)
                .filter(x -> x.getPondId().equals(pondId))
                .orElseThrow(() -> new ResourceNotFoundException("Reading not found: " + readingId));
        if (r.getVoidedAt() != null) throw new BusinessException("Reading already voided");
        if (reason == null || reason.trim().length() < 4) throw new BusinessException("Void reason must be 4+ chars");
        r.setVoidedAt(LocalDateTime.now());
        r.setVoidReason(reason.trim());
        readingRepository.save(r);
    }

    private WaterReadingResponse toResponseBasic(WaterReading r) {
        return toResponse(r, null);
    }

    private WaterReadingResponse toResponse(WaterReading r, Map<com.agriva.fishery.model.enums.WaterParameter, WaterStatus> perParam) {
        Map<String, String> perParamStr = perParam == null ? null :
                perParam.entrySet().stream().collect(Collectors.toMap(e -> e.getKey().name(), e -> e.getValue().name()));
        return WaterReadingResponse.builder()
                .id(r.getId()).pondId(r.getPondId())
                .measuredAt(r.getMeasuredAt()).session(r.getSession()).source(r.getSource())
                .temperatureC(r.getTemperatureC())
                .dissolvedOxygenMgL(r.getDissolvedOxygenMgL())
                .ph(r.getPh())
                .ammoniaMgL(r.getAmmoniaMgL())
                .nitriteMgL(r.getNitriteMgL())
                .nitrateMgL(r.getNitrateMgL())
                .alkalinityMgL(r.getAlkalinityMgL())
                .hardnessMgL(r.getHardnessMgL())
                .salinityPpt(r.getSalinityPpt())
                .turbidityNtu(r.getTurbidityNtu())
                .status(r.getStatus())
                .perParameterStatus(perParamStr)
                .notes(r.getNotes())
                .voided(r.getVoidedAt() != null)
                .createdAt(r.getCreatedAt())
                .build();
    }
}