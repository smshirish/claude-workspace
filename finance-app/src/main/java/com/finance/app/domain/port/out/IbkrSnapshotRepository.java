package com.finance.app.domain.port.out;

import com.finance.app.domain.model.IbkrSnapshot;
import com.finance.app.domain.model.ImportRecord;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface IbkrSnapshotRepository {
    void save(IbkrSnapshot snapshot);
    void save(IbkrSnapshot snapshot, LocalDateTime importedAt);
    Optional<IbkrSnapshot> findLatest();
    List<LocalDate> findAllReportDates();
    List<ImportRecord> findAllImports();
    Optional<IbkrSnapshot> findByImportId(String importId);
}
