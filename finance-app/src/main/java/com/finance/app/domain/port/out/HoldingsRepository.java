package com.finance.app.domain.port.out;

import com.finance.app.domain.model.HoldingsImport;
import com.finance.app.domain.model.HoldingsImportRecord;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface HoldingsRepository {
    /** Stores the import and returns its new id. */
    String save(HoldingsImport holdingsImport, LocalDateTime importedAt);
    List<HoldingsImportRecord> findAllImports();
    Optional<HoldingsImport> findLatest();
    Optional<HoldingsImport> findByImportId(String importId);
}
