package com.agriva.shared.exception;


public class InactivePondException extends RuntimeException {

    public InactivePondException(String pondName) {
        super(String.format(
                "Pond \"%s\" is inactive. Reactivate it before stocking, harvesting, or transferring fish.",
                pondName));
    }
}