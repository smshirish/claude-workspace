package com.finance.app.domain.model.importing;

import java.time.LocalDate;
import java.util.List;

public record ParseResult(LocalDate asOfDate, List<ImportRow> rows, List<ImportError> errors) {
    public boolean hasErrors() { throw new UnsupportedOperationException("not implemented"); }
}
