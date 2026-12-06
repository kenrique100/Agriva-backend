package com.agriva.shared.exception;

import lombok.Getter;

@Getter
public class StockNotEmptyException extends RuntimeException {

    private final String pondName;
    private final long remainingQuantity;

    public StockNotEmptyException(String pondName, long remainingQuantity) {
        super(String.format(
                "Pond \"%s\" still has %d fish. Harvest, transfer, or write them off before deleting.",
                pondName, remainingQuantity));
        this.pondName = pondName;
        this.remainingQuantity = remainingQuantity;
    }

}