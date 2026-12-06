package com.finance.app.domain.model;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static com.finance.app.testsupport.TradeTestSupport.trade;
import static org.assertj.core.api.Assertions.assertThat;

class TradeMergeTest {

    private static final LocalDateTime T = LocalDateTime.of(2026, 11, 20, 10, 30);

    private static IbkrTrade t(String sym, LocalDateTime dt, String qty, String price, String id) {
        return trade(sym, dt, qty, price, id);
    }

    // T.TM1
    @Test
    void addMissing_emptyStored_addsAllInOrder() {
        var a = t("AAPL", T, "5", "150", null);
        var b = t("MSFT", T, "3", "400", null);

        assertThat(TradeMerge.addMissing(List.of(), List.of(a, b))).containsExactly(a, b);
    }

    // T.TM2
    @Test
    void addMissing_equalOnKey_skippedEvenIfOtherFieldsDiffer() {
        var stored = trade("AAPL", T, "5", "150", "999", "-1", "7", "USD", "FLEX-1");
        var incoming = trade("AAPL", T.withSecond(0), "5.00", "150.0", "111", "-2", "9", "USD", null);

        assertThat(TradeMerge.addMissing(List.of(stored), List.of(incoming))).containsExactly(stored);
    }

    // T.TM3
    @Test
    void addMissing_secondsIgnored_minuteCompared() {
        var stored = t("AAPL", T, "5", "150", "X");
        var incoming = t("AAPL", T.plusSeconds(45), "5", "150", null);

        assertThat(TradeMerge.addMissing(List.of(stored), List.of(incoming))).hasSize(1);
    }

    // T.TM4
    @Test
    void addMissing_anyKeyFieldDiffers_added() {
        var stored = t("AAPL", T, "5", "150", "X");
        var diffSymbol = t("AAPX", T, "5", "150", null);
        var diffMinute = t("AAPL", T.plusMinutes(1), "5", "150", null);
        var diffQty = t("AAPL", T, "6", "150", null);
        var diffPrice = t("AAPL", T, "5", "150.01", null);

        List<IbkrTrade> result = TradeMerge.addMissing(List.of(stored),
                List.of(diffSymbol, diffMinute, diffQty, diffPrice));

        assertThat(result).containsExactly(stored, diffSymbol, diffMinute, diffQty, diffPrice);
    }

    // T.TM5
    @Test
    void addMissing_threeIdenticalIncomingOneStored_addsTwo() {
        var stored = t("AAPL", T, "5", "150", "X");
        var i = t("AAPL", T, "5", "150", null);

        assertThat(TradeMerge.addMissing(List.of(stored), List.of(i, i, i))).hasSize(3);
    }

    // T.TM6
    @Test
    void addMissing_oneIncomingTwoStored_addsNone() {
        var s1 = t("AAPL", T, "5", "150", "X1");
        var s2 = t("AAPL", T, "5", "150", "X2");
        var i = t("AAPL", T, "5", "150", null);

        assertThat(TradeMerge.addMissing(List.of(s1, s2), List.of(i))).containsExactly(s1, s2);
    }

    // T.TM7
    @Test
    void addMissing_storedReturnedFirstAndUnchanged() {
        var s = t("AAPL", T, "5", "150", "X");
        var n = t("MSFT", T, "1", "10", null);

        assertThat(TradeMerge.addMissing(List.of(s), List.of(n))).containsExactly(s, n);
    }
}
