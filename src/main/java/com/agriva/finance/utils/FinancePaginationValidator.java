package com.agriva.finance.utils;

import com.agriva.shared.exception.BusinessException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import java.util.Set;

@Component
public class FinancePaginationValidator {

    private static final int MAX_SIZE = 10;

    public PageRequest validate(int page, int size, Sort sort, Set<String> allowedSortFields, String requestedField) {
        if (page < 0) throw new BusinessException("Page must be >= 0");
        if (size < 1 || size > MAX_SIZE) {
            throw new BusinessException("Size must be between 1 and " + MAX_SIZE);
        }
        if (requestedField != null && !allowedSortFields.contains(requestedField)) {
            throw new BusinessException("Invalid sort field: " + requestedField);
        }
        return PageRequest.of(page, size, sort);
    }
}