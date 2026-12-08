package com.finance.app.domain.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public class FxRates {

    public record RateResult(BigDecimal value, boolean isFallback, LocalDate date) {
        public RateResult(BigDecimal value, boolean isFallback) {
            this(value, isFallback, null);
        }
    }

    private final Map<String, BigDecimal> rates;

    private FxRates(Map<String, BigDecimal> rates) {
        this.rates = Map.copyOf(rates);
    }

    public static FxRates of(Map<String, BigDecimal> rates) {
        return new FxRates(rates);
    }

    public static FxRates empty() {
        return new FxRates(Map.of());
    }

    public RateResult rate(String currency) {
        BigDecimal r = rates.get(currency);
        return r != null ? new RateResult(r, false) : new RateResult(BigDecimal.ONE, true);
    }

    public FxRates withIbkrRates(List<IbkrFxRate> rates) {
        throw new UnsupportedOperationException("not implemented");
    }

    public LocalDate date() {
        throw new UnsupportedOperationException("not implemented");
    }
}
