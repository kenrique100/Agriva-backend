package com.agriva.shared.exception;

import lombok.Getter;

@Getter
public class OptimisticLockException extends RuntimeException {

    private final long expectedVersion;
    private final long actualVersion;

    public OptimisticLockException(long expectedVersion, long actualVersion) {
        super("The record was modified by someone else (expected version "
                + expectedVersion + ", actual " + actualVersion + "). Reload and try again.");
        this.expectedVersion = expectedVersion;
        this.actualVersion = actualVersion;
    }

}