package com.finance.app.domain.model;

import com.finance.app.domain.model.PortfolioView.IbkrHoldingRow;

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

    public List<IbkrHoldingRow> apply(List<IbkrHoldingRow> rows) {
        return rows.stream()
                .filter(row -> matches(row.symbol(), symbol) && matches(row.assetClass(), assetClass))
                .sorted(comparator())
                .toList();
    }

    private Comparator<IbkrHoldingRow> comparator() {
        if (sortField == null) {
            return (a, b) -> 0;   // stable sort: keeps the snapshot's order
        }
        Comparator<IbkrHoldingRow> comparator = switch (sortField) {
            case SYMBOL         -> Comparator.comparing(IbkrHoldingRow::symbol);
            case ASSET_CLASS    -> Comparator.comparing(IbkrHoldingRow::assetClass);
            case POSITION_VALUE -> Comparator.comparing(IbkrHoldingRow::positionValueChf);
            case UNREALISED_PNL -> Comparator.comparing(IbkrHoldingRow::unrealisedPnlChf);
        };
        return direction == SortDirection.DESC ? comparator.reversed() : comparator;
    }

    private static boolean matches(String value, String filter) {
        return value.toLowerCase(Locale.ROOT).contains(filter.strip().toLowerCase(Locale.ROOT));
    }
}
