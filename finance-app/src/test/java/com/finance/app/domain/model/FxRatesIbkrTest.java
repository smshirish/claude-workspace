package com.finance.app.domain.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class FxRatesIbkrTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 4);
    private final FxRates json = FxRates.of(Map.of("USD", new BigDecimal("0.90")));

    // T.FXI1
    @Test
    void rate_ibkrAndJson_ibkrWinsWithDate() {
        var rates = json.withIbkrRates(List.of(new IbkrFxRate("USD", "CHF", DATE, new BigDecimal("0.85"))));

        var result = rates.rate("USD");

        assertThat(result.value()).isEqualByComparingTo("0.85");
        assertThat(result.isFallback()).isFalse();
        assertThat(result.date()).isEqualTo(DATE);
    }

    // T.FXI2
    @Test
    void rate_onlyJson_noDateNotFallback() {
        var result = json.rate("USD");

        assertThat(result.value()).isEqualByComparingTo("0.90");
        assertThat(result.isFallback()).isFalse();
        assertThat(result.date()).isNull();
    }

    // T.FXI3
    @Test
    void rate_neither_oneAsFallbackWithoutDate() {
        var result = json.withIbkrRates(List.of()).rate("JPY");

        assertThat(result.value()).isEqualByComparingTo("1");
        assertThat(result.isFallback()).isTrue();
        assertThat(result.date()).isNull();
    }

    // T.FXI4
    @Test
    void rate_ibkrNonChfTarget_ignored() {
        var rates = json.withIbkrRates(List.of(new IbkrFxRate("USD", "EUR", DATE, new BigDecimal("0.95"))));

        assertThat(rates.rate("USD").value()).isEqualByComparingTo("0.90");
        assertThat(rates.rate("USD").date()).isNull();
    }
}
