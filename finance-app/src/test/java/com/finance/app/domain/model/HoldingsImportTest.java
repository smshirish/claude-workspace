package com.finance.app.domain.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** #35 R1, R2: an import has exactly one, non-blank platform. */
class HoldingsImportTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 4);

    private static Holding holding(String platform) {
        return new Holding(platform, "AAPL", "Apple", "STK", "USD", BigDecimal.TEN, BigDecimal.TEN,
                BigDecimal.TEN, BigDecimal.TEN, BigDecimal.ONE, DATE);
    }

    // T.HIM1
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" "})
    void blankPlatform_isRejected(String platform) {
        assertThatThrownBy(() -> new HoldingsImport(platform, DATE, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // T.HIM2
    @Test
    void holdingWithOtherPlatform_isRejected() {
        assertThatThrownBy(() -> new HoldingsImport("IBKR", DATE, List.of(holding("IBKR"), holding("UBS"))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // T.HIM3
    @Test
    void emptyHoldings_isAccepted() {
        var sut = new HoldingsImport("IBKR", DATE, List.of());

        assertThat(sut.holdings()).isEmpty();
        assertThat(sut.platform()).isEqualTo("IBKR");
    }

    // T.HIM4
    @Test
    void matchingHoldings_areKept() {
        var sut = new HoldingsImport("UBS", DATE, List.of(holding("UBS")));

        assertThat(sut.holdings()).hasSize(1);
    }
}
