package com.agriva.payroll.utils;

import com.agriva.shared.exception.BusinessException;
import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
public class SalaryValidator {

    public void validate(String personnelStatus) {
        if (personnelStatus == null || personnelStatus.isBlank()) return;
        String s = personnelStatus.trim().toUpperCase(Locale.ROOT);
        if ("TERMINATED".equals(s)) {
            throw new BusinessException("Cannot pay salary to terminated personnel");
        }
        if ("SUSPENDED".equals(s)) {
            throw new BusinessException("Cannot pay salary to suspended personnel");
        }
    }
}