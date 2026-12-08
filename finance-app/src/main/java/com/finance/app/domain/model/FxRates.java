package com.finance.app.domain.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class FxRates {

    public record RateResult(BigDecimal value, boolean isFallback, LocalDate date) {
        public RateResult(BigDecimal value, boolean isFallback) {
            this(value, isFallback, null);
        }
    }

    private final Map<String, BigDecimal> rates;

    /** Stored IBKR rates to CHF by source currency; they take precedence over {@code rates}. */
    private final Map<String, IbkrFxRate> ibkrRates;

    private FxRates(Map<String, BigDecimal> rates) {
        this(rates, Map.of());
    }

    private FxRates(Map<String, BigDecimal> rates, Map<String, IbkrFxRate> ibkrRates) {
        this.rates = Map.copyOf(rates);
        this.ibkrRates = Map.copyOf(ibkrRates);
    }

    public static FxRates of(Map<String, BigDecimal> rates) {
        return new FxRates(rates);
    }

    public static FxRates empty() {
        return new FxRates(Map.of());
    }

    public RateResult rate(String currency) {
        IbkrFxRate ibkr = ibkrRates.get(currency);
        if (ibkr != null) return new RateResult(ibkr.rate(), false, ibkr.date());
        BigDecimal r = rates.get(currency);
        return r != null ? new RateResult(r, false) : new RateResult(BigDecimal.ONE, true);
    }

    public FxRates withIbkrRates(List<IbkrFxRate> incoming) {
        Map<String, IbkrFxRate> toChf = new HashMap<>(ibkrRates);
        for (IbkrFxRate r : incoming) {
            if ("CHF".equals(r.toCurrency())) toChf.put(r.fromCurrency(), r);
        }
        return new FxRates(rates, toChf);
    }
}
