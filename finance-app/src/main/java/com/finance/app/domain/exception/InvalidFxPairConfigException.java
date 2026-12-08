package com.finance.app.domain.exception;

public class InvalidFxPairConfigException extends RuntimeException {

    public InvalidFxPairConfigException(String message) {
        super(message);
    }
}
