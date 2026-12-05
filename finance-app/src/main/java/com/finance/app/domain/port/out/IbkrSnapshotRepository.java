package com.finance.app.domain.port.out;

import com.finance.app.domain.model.IbkrSnapshot;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface IbkrSnapshotRepository {
    void save(IbkrSnapshot snapshot);
    Optional<IbkrSnapshot> findLatest();
    List<LocalDate> findAllReportDates();
}
