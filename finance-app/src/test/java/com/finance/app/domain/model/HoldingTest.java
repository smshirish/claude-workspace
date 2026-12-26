package com.finance.app.domain.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** #35 R1: a holding needs a non-blank platform. */
class HoldingTest {

    private static Holding holding(String platform) {
        return new Holding(platform, "AAPL", "Apple", "STK", "USD", BigDecimal.TEN, BigDecimal.TEN,
                BigDecimal.TEN, BigDecimal.TEN, BigDecimal.ONE, LocalDate.of(2026, 12, 4));
    }

    // T.HOL1
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void nullEmptyOrBlankPlatform_isRejected(String platform) {
        assertThatThrownBy(() -> holding(platform)).isInstanceOf(IllegalArgumentException.class);
    }

    // T.HOL2
    @Test
    void ibkrPlatform_isAccepted() {
        assertThat(holding("IBKR").platform()).isEqualTo("IBKR");
    }
}
