package com.finance.app.domain.model;

import com.finance.app.domain.model.PortfolioView.HoldingRow;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Filter and sort order for the IBKR holdings table. A null sort field keeps the snapshot's order.
 * Money fields sort by CHF value, because rows are in different currencies.
 */
public record HoldingsQuery(String symbol, String assetClass, HoldingSortField sortField, SortDirection direction) {

    public boolean isFiltered() {
        return !symbol.isBlank() || !assetClass.isBlank();
    }

    public List<HoldingRow> apply(List<HoldingRow> rows) {
        return rows.stream()
                .filter(row -> matches(row.symbol(), symbol) && matches(row.assetClass(), assetClass))
                .sorted(comparator())
                .toList();
    }

    private Comparator<HoldingRow> comparator() {
        if (sortField == null) {
            return (a, b) -> 0;   // stable sort: keeps the snapshot's order
        }
        Comparator<HoldingRow> comparator = switch (sortField) {
            case SYMBOL         -> Comparator.comparing(HoldingRow::symbol);
            case ASSET_CLASS    -> Comparator.comparing(HoldingRow::assetClass);
            case POSITION_VALUE -> Comparator.comparing(HoldingRow::positionValueChf);
            case UNREALISED_PNL -> Comparator.comparing(HoldingRow::unrealisedPnlChf);
        };
        return direction == SortDirection.DESC ? comparator.reversed() : comparator;
    }

    private static boolean matches(String value, String filter) {
        return value.toLowerCase(Locale.ROOT).contains(filter.strip().toLowerCase(Locale.ROOT));
    }
}
