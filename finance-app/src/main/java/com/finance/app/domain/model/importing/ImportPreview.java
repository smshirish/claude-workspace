package com.finance.app.domain.model.importing;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

public record ImportPreview(ImportDataType dataType, String formatName, LocalDate asOfDate,
                            List<String> columns, List<ImportRow> rows,
                            List<ImportError> errors) implements Serializable {
    public int rowCount() { throw new UnsupportedOperationException("not implemented"); }
    public boolean hasErrors() { throw new UnsupportedOperationException("not implemented"); }
    public Set<Integer> errorRowNumbers() { throw new UnsupportedOperationException("not implemented"); }
}
