package com.agriva.shared.exception;

import lombok.Getter;

import java.time.LocalDate;

@Getter
public class HarvestDuringWithdrawalException extends RuntimeException {

    private final String species;
    private final LocalDate withdrawalEndsOn;

    public HarvestDuringWithdrawalException(String species, LocalDate withdrawalEndsOn) {
        super(String.format(
                "Species '%s' is under treatment withdrawal until %s. "
                        + "Wait until that date, or override with an explicit reason.",
                species, withdrawalEndsOn));
        this.species = species;
        this.withdrawalEndsOn = withdrawalEndsOn;
    }

}