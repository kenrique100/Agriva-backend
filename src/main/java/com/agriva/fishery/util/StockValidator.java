package com.agriva.fishery.util;

import com.agriva.fishery.model.entity.PondStock;
import com.agriva.shared.exception.BusinessException;

import java.time.LocalDate;

public final class StockValidator {

    private StockValidator() {}

    public static void validateEventDate(PondStock stock, LocalDate eventDate, String label) {
        if (eventDate != null && stock.getStockedAt() != null
                && eventDate.isBefore(stock.getStockedAt())) {
            throw new BusinessException(String.format(
                    "%s %s cannot precede the stocking date %s for species '%s'",
                    label, eventDate, stock.getStockedAt(), stock.getSpecies()));
        }
    }

    public static void validateNotFuture(LocalDate eventDate, LocalDate today, String label) {
        if (eventDate != null && eventDate.isAfter(today)) {
            throw new BusinessException(label + " cannot be in the future");
        }
    }
}