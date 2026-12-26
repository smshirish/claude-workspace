package com.finance.app.domain.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** A stored holdings import as listed in the import selector. */
public record HoldingsImportRecord(String id, LocalDate date, LocalDateTime importedAt, String platform) {

    public ImportRecord toImportRecord() {
        return new ImportRecord(id, date, importedAt);
    }
}
