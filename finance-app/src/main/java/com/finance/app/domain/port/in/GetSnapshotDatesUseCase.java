package com.finance.app.domain.port.in;

import java.time.LocalDate;
import java.util.List;

public interface GetSnapshotDatesUseCase {
    List<LocalDate> getSnapshotDates();
}
