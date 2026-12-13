package com.agriva.payroll.utils;

import com.agriva.payroll.repository.SalaryPaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class SalaryReferenceGenerator {

    private static final int REF_SUFFIX_LEN = 12;
    private static final int MAX_ATTEMPTS = 10;

    private final SalaryPaymentRepository salaryRepository;

    public String generate() {
        String candidate;
        int attempt = 0;
        do {
            String suffix = UUID.randomUUID().toString().replace("-", "")
                    .substring(0, REF_SUFFIX_LEN).toUpperCase();
            candidate = "SAL-" + LocalDate.now().getYear() + "-" + suffix;
            attempt++;
        } while (salaryRepository.existsByPaymentReference(candidate) && attempt < MAX_ATTEMPTS);
        return candidate;
    }
}