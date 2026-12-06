package com.finance.app.domain.model.importing;

import java.time.LocalDate;
import java.util.List;

/** {@code extra} carries format-specific data (e.g. trades) from parse to map; may be null. */
public record ParseResult(LocalDate asOfDate, List<ImportRow> rows, List<ImportError> errors, Object extra,
                          DateRange dateRange) {
    public ParseResult(LocalDate asOfDate, List<ImportRow> rows, List<ImportError> errors, Object extra) {
        this(asOfDate, rows, errors, extra, null);
    }

    public ParseResult(LocalDate asOfDate, List<ImportRow> rows, List<ImportError> errors) {
        this(asOfDate, rows, errors, null, null);
    }

    public boolean hasErrors() { return !errors.isEmpty(); }
}
