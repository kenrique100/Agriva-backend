package com.agriva.feeding.service.impl;

import com.agriva.feeding.port.ConsumerType;
import com.agriva.feeding.port.FeedingHistoryPort;
import com.agriva.feeding.repository.FeedingEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class FeedingHistoryAdapter implements FeedingHistoryPort {

    private final FeedingEventRepository feedingEventRepository;

    @Override
    @Transactional(readOnly = true)
    public BigDecimal totalFeedConsumedKg(UUID farmId,
                                          ConsumerType consumerType,
                                          UUID consumerId,
                                          LocalDate from,
                                          LocalDate to) {
        BigDecimal sum = feedingEventRepository.sumQuantityKgInRange(
                farmId, consumerType, consumerId, from, to);
        return sum == null ? BigDecimal.ZERO : sum;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DailyFeedConsumption> dailyFeedConsumed(UUID farmId,
                                                        ConsumerType consumerType,
                                                        UUID consumerId,
                                                        LocalDate from,
                                                        LocalDate to) {
        return feedingEventRepository.sumQuantityKgByDay(
                        farmId, consumerType, consumerId, from, to)
                .stream()
                .map(row -> new DailyFeedConsumption(
                        toLocalDate(row[0]),
                        toBigDecimal(row[1]),
                        toInt(row[2])))
                .toList();
    }

    private static LocalDate toLocalDate(Object o) {
        return switch (o) {
            case null -> null;
            case LocalDate ld -> ld;
            case java.sql.Date sd -> sd.toLocalDate();
            case java.util.Date ud -> new java.sql.Date(ud.getTime()).toLocalDate();
            default -> throw new IllegalStateException(
                    "Cannot convert value of type " + o.getClass().getName() + " to LocalDate");
        };
    }

    private static BigDecimal toBigDecimal(Object o) {
        return switch (o) {
            case null -> BigDecimal.ZERO;
            case BigDecimal bd -> bd;
            case Number n -> new BigDecimal(n.toString());
            default -> throw new IllegalStateException(
                    "Cannot convert value of type " + o.getClass().getName() + " to BigDecimal");
        };
    }

    private static int toInt(Object o) {
        if (o == null) return 0;
        if (o instanceof Number n) return n.intValue();
        throw new IllegalStateException(
                "Cannot convert value of type " + o.getClass().getName() + " to int");
    }
}