package com.finance.app.domain.model;

import com.finance.app.domain.model.PortfolioView.IbkrHoldingRow;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static com.finance.app.domain.model.HoldingSortField.*;
import static com.finance.app.domain.model.SortDirection.*;
import static org.assertj.core.api.Assertions.assertThat;

class HoldingsQueryTest {

    // SONY has the largest native amounts but the smallest CHF value
    private static final List<IbkrHoldingRow> ROWS = List.of(
            row("SONY", "STK", "10000", "500", "0.006"),
            row("AAPL", "STK", "1000", "-20", "0.9"),
            row("VT", "ETF", "2000", "50", "0.9"));

    @Test
    void noSortField_keepsSnapshotOrder() {
        assertThat(symbols("", "", null, ASC)).containsExactly("SONY", "AAPL", "VT");
    }

    @Test
    void sortsTextFields_inBothDirections() {
        assertThat(symbols("", "", SYMBOL, ASC)).containsExactly("AAPL", "SONY", "VT");
        assertThat(symbols("", "", SYMBOL, DESC)).containsExactly("VT", "SONY", "AAPL");
        assertThat(symbols("", "", ASSET_CLASS, ASC)).containsExactly("VT", "SONY", "AAPL");
    }

    @Test
    void sortsMoneyFields_byChfValue() {
        assertThat(symbols("", "", POSITION_VALUE, DESC)).containsExactly("VT", "AAPL", "SONY");
        assertThat(symbols("", "", UNREALISED_PNL, ASC)).containsExactly("AAPL", "SONY", "VT");
    }

    @Test
    void filter_isPartialCaseInsensitiveTrimmed_andCombinesWithAnd() {
        assertThat(symbols(" aap ", "", null, ASC)).containsExactly("AAPL");
        assertThat(symbols("", "st", null, ASC)).containsExactly("SONY", "AAPL");
        assertThat(symbols("s", "etf", null, ASC)).isEmpty();
    }

    private static List<String> symbols(String symbol, String assetClass, HoldingSortField field, SortDirection dir) {
        return new HoldingsQuery(symbol, assetClass, field, dir).apply(ROWS).stream()
                .map(IbkrHoldingRow::symbol).toList();
    }

    private static IbkrHoldingRow row(String symbol, String assetClass, String value, String pnl, String rate) {
        var fx = new BigDecimal(rate);
        var one = BigDecimal.ONE;
        return new IbkrHoldingRow(symbol, "d", assetClass, "USD", one, one, one, new BigDecimal(value),
                new BigDecimal(pnl), new BigDecimal(pnl).multiply(fx), LocalDate.of(2026, 12, 1), fx, false);
    }
}
