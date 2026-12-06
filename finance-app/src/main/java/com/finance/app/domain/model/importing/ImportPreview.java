package com.finance.app.domain.model.importing;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public record ImportPreview(ImportDataType dataType, String formatName, LocalDate asOfDate,
                            List<String> columns, List<ImportRow> rows,
                            List<ImportError> errors, DateRange dateRange) implements Serializable {
    public ImportPreview(ImportDataType dataType, String formatName, LocalDate asOfDate,
                         List<String> columns, List<ImportRow> rows, List<ImportError> errors) {
        this(dataType, formatName, asOfDate, columns, rows, errors, null);
    }

    public int rowCount() { return rows.size(); }
    public boolean hasErrors() { return !errors.isEmpty(); }
    public Set<Integer> errorRowNumbers() {
        return errors.stream().map(ImportError::rowNumber).collect(Collectors.toCollection(LinkedHashSet::new));
    }
}
