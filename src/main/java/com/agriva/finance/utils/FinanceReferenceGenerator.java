package com.agriva.finance.utils;

import com.agriva.finance.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class FinanceReferenceGenerator {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final int MAX_ATTEMPTS = 10;

    private final TransactionRepository txRepo;

    public String generate(UUID farmId) {
        String date = LocalDateTime.now().format(DATE_FORMAT);
        for (int i = 0; i < MAX_ATTEMPTS; i++) {
            String candidate = "TXN-" + date + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            if (!txRepo.existsByFarmIdAndTransactionRefLive(farmId, candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Unable to generate unique transaction reference");
    }

    public String generateBackfillRef(UUID farmId, LocalDateTime date) {
        String datePart = date.format(DATE_FORMAT);
        for (int i = 0; i < MAX_ATTEMPTS; i++) {
            String candidate = "TXN-BF-" + datePart + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            if (!txRepo.existsByFarmIdAndTransactionRefLive(farmId, candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Unable to generate unique backfill reference");
    }
}