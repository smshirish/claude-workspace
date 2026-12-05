package com.finance.app.domain.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;

class FxRatesTest {

    // T.FX1
    @Test
    void rate_knownCurrency_returnsConfiguredRate() {
        var rates = FxRates.of(Map.of("USD", new BigDecimal("0.90")));

        FxRates.RateResult result = rates.rate("USD");

        assertThat(result.value()).isEqualByComparingTo("0.90");
        assertThat(result.isFallback()).isFalse();
    }

    // T.FX2
    @Test
    void rate_unknownCurrency_returnsBigDecimalOneWithFallback() {
        var rates = FxRates.of(Map.of("EUR", new BigDecimal("1.05")));

        FxRates.RateResult result = rates.rate("JPY");

        assertThat(result.value()).isEqualByComparingTo(BigDecimal.ONE);
        assertThat(result.isFallback()).isTrue();
    }
}
