package com.finance.app.domain.exception;

public class IbkrImportException extends AccountImportException {

    public IbkrImportException(String message) {
        super(message);
    }

    public IbkrImportException(String message, Throwable cause) {
        super(message, cause);
    }
}
