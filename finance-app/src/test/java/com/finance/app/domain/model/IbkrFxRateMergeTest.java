package com.finance.app.domain.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class IbkrFxRateMergeTest {

    private static IbkrFxRate rate(String from, int day, String value) {
        return new IbkrFxRate(from, "CHF", LocalDate.of(2026, 12, day), new BigDecimal(value));
    }

    // T.FXM1
    @Test
    void merge_laterUsd_updatesUsdAndKeepsEur() {
        var merged = IbkrFxRateMerge.merge(
                List.of(rate("USD", 2, "0.81"), rate("EUR", 2, "0.91")),
                List.of(rate("USD", 4, "0.85")));

        assertThat(merged).containsExactlyInAnyOrder(rate("USD", 4, "0.85"), rate("EUR", 2, "0.91"));
    }

    // T.FXM2
    @Test
    void merge_olderIncoming_keepsStored() {
        var merged = IbkrFxRateMerge.merge(List.of(rate("USD", 4, "0.85")), List.of(rate("USD", 2, "0.81")));

        assertThat(merged).containsExactly(rate("USD", 4, "0.85"));
    }

    // T.FXM3
    @Test
    void merge_sameDateDifferentRate_replaced() {
        var merged = IbkrFxRateMerge.merge(List.of(rate("USD", 4, "0.85")), List.of(rate("USD", 4, "0.86")));

        assertThat(merged).containsExactly(rate("USD", 4, "0.86"));
    }

    // T.FXM4
    @Test
    void merge_emptyStored_returnsIncoming() {
        var merged = IbkrFxRateMerge.merge(List.of(), List.of(rate("USD", 4, "0.85"), rate("EUR", 4, "0.92")));

        assertThat(merged).containsExactlyInAnyOrder(rate("USD", 4, "0.85"), rate("EUR", 4, "0.92"));
    }
}
