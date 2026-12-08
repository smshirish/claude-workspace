package com.finance.app.domain.model;

public record CurrencyPair(String from, String to) {

    public static CurrencyPair parse(String value) {
        throw new UnsupportedOperationException("not implemented");
    }

    @Override
    public String toString() {
        throw new UnsupportedOperationException("not implemented");
    }
}
