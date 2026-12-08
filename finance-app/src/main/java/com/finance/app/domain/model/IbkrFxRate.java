package com.finance.app.domain.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

public record IbkrFxRate(String fromCurrency, String toCurrency, LocalDate date, BigDecimal rate) implements Serializable {

    public String pair() {
        throw new UnsupportedOperationException("not implemented");
    }
}
