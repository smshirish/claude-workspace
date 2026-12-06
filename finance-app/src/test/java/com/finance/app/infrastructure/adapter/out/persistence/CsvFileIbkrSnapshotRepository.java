package com.finance.app.infrastructure.adapter.out.persistence;

import com.finance.app.domain.model.IbkrSnapshot;
import com.finance.app.domain.port.out.IbkrSnapshotRepository;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

// Stub — replace with production class when src/main/java/…/CsvFileIbkrSnapshotRepository.java is written.
public class CsvFileIbkrSnapshotRepository implements IbkrSnapshotRepository {

    public CsvFileIbkrSnapshotRepository(Path dataDir) {}

    @Override
    public void save(IbkrSnapshot snapshot) {
        throw new UnsupportedOperationException("not implemented");
    }

    @Override
    public Optional<IbkrSnapshot> findLatest() {
        throw new UnsupportedOperationException("not implemented");
    }

    @Override
    public List<LocalDate> findAllReportDates() {
        throw new UnsupportedOperationException("not implemented");
    }
}
