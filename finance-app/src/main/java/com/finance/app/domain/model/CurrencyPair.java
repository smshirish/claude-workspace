package com.finance.app.domain.model;

import java.util.regex.Pattern;

public record CurrencyPair(String from, String to) {

    private static final Pattern FORMAT = Pattern.compile("[A-Z]{3}/[A-Z]{3}");

    public static CurrencyPair parse(String value) {
        if (value == null || !FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid currency pair '" + value + "', expected FROM/TO");
        }
        return new CurrencyPair(value.substring(0, 3), value.substring(4));
    }

    @Override
    public String toString() {
        return from + "/" + to;
    }
}
