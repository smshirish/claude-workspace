package com.finance.app.domain.exception;

import java.util.List;

public class UnrecognisedFormatException extends RuntimeException {
    private final List<String> supportedFormats;

    public UnrecognisedFormatException(List<String> supportedFormats) {
        super("Unrecognised file format. Supported formats: " + String.join(", ", supportedFormats) + ".");
        this.supportedFormats = supportedFormats;
    }

    public List<String> supportedFormats() { return supportedFormats; }
}
