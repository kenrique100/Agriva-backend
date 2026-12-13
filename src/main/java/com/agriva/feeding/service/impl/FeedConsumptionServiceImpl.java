package com.agriva.feeding.service.impl;

import com.agriva.feeding.mapper.FeedFeedingMapper;
import com.agriva.feeding.model.dto.request.FeedingRequest;
import com.agriva.feeding.model.dto.response.FeedingEventResponse;
import com.agriva.feeding.model.entity.FarmFeedStore;
import com.agriva.feeding.model.entity.FeedingEvent;
import com.agriva.feeding.port.ConsumerSnapshot;
import com.agriva.feeding.port.ConsumerType;
import com.agriva.feeding.port.FeedConsumerPort;
import com.agriva.feeding.repository.FeedBatchRepository;
import com.agriva.feeding.repository.FeedingEventRepository;
import com.agriva.feeding.service.FeedConsumptionService;
import com.agriva.feeding.service.FeedLotService;
import com.agriva.feeding.service.FeedStoreService;
import com.agriva.shared.exception.BusinessException;
import com.agriva.shared.exception.ConsumerNotFoundInDomainException;
import com.agriva.shared.exception.InsufficientFeedStoreException;
import com.agriva.shared.exception.ResourceNotFoundException;
import com.agriva.shared.exception.UnregisteredConsumerTypeException;
import com.agriva.shared.port.FisheryBatchPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class FeedConsumptionServiceImpl implements FeedConsumptionService {

    private final List<FeedConsumerPort> consumerPorts;
    private final FeedingEventRepository feedingEventRepository;
    private final FeedBatchRepository feedBatchRepository;
    private final FisheryBatchPort fisheryBatchPort;
    private final FeedStoreService feedStoreService;
    private final FeedLotService feedLotService;
    private final FeedFeedingMapper mapper;

    @Value("${agriva.feeding.overfeed-threshold-percent:8.0}")
    private double overfeedThresholdPercent;

    @Override
    @Transactional
    public FeedingEventResponse feed(FeedingRequest request, UUID farmId, UUID userId) {
        if (request.getQuantityKg() == null || request.getQuantityKg().signum() <= 0) {
            throw new BusinessException("quantityKg must be positive");
        }
        if (request.getFedAt() == null || request.getFedAt().isAfter(java.time.LocalDate.now())) {
            throw new BusinessException("fedAt cannot be in the future");
        }

        FeedConsumerPort port = resolvePort(request.getConsumerType());

        ConsumerSnapshot snapshot = port.snapshot(farmId, request.getConsumerId())
                .orElseThrow(() -> new ConsumerNotFoundInDomainException(
                        request.getConsumerType().name(), request.getConsumerId()));

        if (snapshot.headcount() == 0L) {
            throw new BusinessException(
                    "Consumer '" + snapshot.displayName()
                            + "' has no live stock — feed is not consumed, record a stocking first");
        }

        if (request.getFeedBatchId() != null) {
            feedBatchRepository.findByIdAndFarmId(request.getFeedBatchId(), farmId)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Feed batch not found with ID: " + request.getFeedBatchId()));
        }

        if (request.getFisheryBatchId() != null) {
            if (!fisheryBatchPort.exists(farmId, request.getFisheryBatchId())) {
                throw new ResourceNotFoundException(
                        "Fishery batch not found with ID: " + request.getFisheryBatchId());
            }
        }

        FarmFeedStore store = feedStoreService.getOrCreateForUpdate(farmId);
        if (store.getQuantityOnHandKg().compareTo(request.getQuantityKg()) < 0) {
            throw new InsufficientFeedStoreException(
                    request.getQuantityKg(), store.getQuantityOnHandKg(), "KG");
        }

        FeedingEvent event = FeedingEvent.builder()
                .farmId(farmId)
                .fisheryBatchId(request.getFisheryBatchId())
                .consumerType(request.getConsumerType())
                .consumerId(request.getConsumerId())
                .consumerDisplayName(snapshot.displayName())
                .consumerHeadcount(snapshot.headcount())
                .consumerStage(snapshot.stage())
                .feedBatchId(request.getFeedBatchId())
                .quantityKg(request.getQuantityKg())
                .fedAt(request.getFedAt())
                .notes(request.getNotes())
                .createdByUserId(userId)
                .build();
        FeedingEvent saved = feedingEventRepository.save(event);

        List<FeedLotService.ConsumptionLine> consumed = feedLotService.consume(
                farmId, request.getFeedBatchId(), request.getQuantityKg(), saved.getId(), userId);

        // Keep the farm-store projection in sync (source of truth for legacy / untracked stock).
        BigDecimal newBalance = store.getQuantityOnHandKg().subtract(request.getQuantityKg());
        store.setQuantityOnHandKg(newBalance);
        feedStoreService.save(store);

        List<String> warnings = buildWarnings(snapshot, request.getQuantityKg());

        log.info("Fed {} kg to {} {} ('{}', headcount={}); farm store now {} kg; "
                        + "fisheryBatch={}; lot consumption={}; warnings={}",
                request.getQuantityKg(), request.getConsumerType(),
                request.getConsumerId(), snapshot.displayName(),
                snapshot.headcount(), newBalance, request.getFisheryBatchId(),
                consumed, warnings);

        FeedingEventResponse resp = mapper.toResponse(saved);
        if (!warnings.isEmpty()) {
            resp.setWarnings(warnings);
        }
        return resp;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<FeedingEventResponse> listFeedings(UUID farmId,
                                                   ConsumerType consumerType,
                                                   UUID consumerId,
                                                   Pageable pageable) {
        if (consumerId != null && consumerType == null) {
            throw new BusinessException(
                    "consumerType is required when consumerId is provided");
        }

        Page<FeedingEvent> page;
        if (consumerType != null && consumerId != null) {
            page = feedingEventRepository.findByFarmIdAndConsumerTypeAndConsumerId(
                    farmId, consumerType, consumerId, pageable);
        } else if (consumerType != null) {
            page = feedingEventRepository.findByFarmIdAndConsumerType(
                    farmId, consumerType, pageable);
        } else {
            page = feedingEventRepository.findByFarmId(farmId, pageable);
        }
        return page.map(mapper::toResponse);
    }

    private List<String> buildWarnings(ConsumerSnapshot snapshot, BigDecimal quantityKg) {
        List<String> warnings = new ArrayList<>();
        BigDecimal biomass = snapshot.biomassKg();
        if (biomass == null || biomass.signum() <= 0) return warnings;

        BigDecimal threshold = BigDecimal.valueOf(overfeedThresholdPercent)
                .divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP);
        BigDecimal max = biomass.multiply(threshold);
        if (quantityKg.compareTo(max) > 0) {
            warnings.add(String.format(
                    "Single feeding of %s kg exceeds %.1f%% of estimated biomass (%s kg) — "
                            + "confirm the amount is correct.",
                    quantityKg.stripTrailingZeros().toPlainString(),
                    overfeedThresholdPercent,
                    biomass.stripTrailingZeros().toPlainString()));
        }
        return warnings;
    }

    private FeedConsumerPort resolvePort(ConsumerType type) {
        return consumerPorts.stream()
                .filter(p -> p.consumerType() == type)
                .findFirst()
                .orElseThrow(() -> new UnregisteredConsumerTypeException(type.name()));
    }
}