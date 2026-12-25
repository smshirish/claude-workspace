package com.finance.app.infrastructure.adapter.out.persistence;

import com.finance.app.domain.model.IbkrPosition;
import com.finance.app.domain.model.IbkrSnapshot;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;

class CsvFileIbkrSnapshotRepositoryTest {

    private static final java.time.LocalDateTime NOW = java.time.LocalDateTime.of(2026, 12, 25, 14, 30, 12, 345_000_000);

    @TempDir
    Path tempDir;

    // T.IBREPO1
    @Test
    void save_thenFindLatest_returnsSavedSnapshot() {
        var sut = new CsvFileIbkrSnapshotRepository(tempDir);
        var snapshot = aSnapshot(LocalDate.of(2024, 12, 1));

        sut.save(snapshot, NOW);
        Optional<IbkrSnapshot> result = sut.findLatest();

        assertThat(result).isPresent();
        assertThat(result.get().reportDate()).isEqualTo(LocalDate.of(2024, 12, 1));
        assertThat(result.get().positions()).hasSize(1);
        assertThat(result.get().positions().get(0).symbol()).isEqualTo("AAPL");
    }

    // T.IBREPO2
    @Test
    void twoSnapshotsWithDifferentDates_findLatest_returnsLatestByReportDate() {
        var sut = new CsvFileIbkrSnapshotRepository(tempDir);
        sut.save(aSnapshot(LocalDate.of(2024, 11, 1)), NOW);
        sut.save(aSnapshot(LocalDate.of(2024, 12, 1)), NOW.plusMinutes(1));

        Optional<IbkrSnapshot> result = sut.findLatest();

        assertThat(result).isPresent();
        assertThat(result.get().reportDate()).isEqualTo(LocalDate.of(2024, 12, 1));
    }

    // T.IBREPO3
    @Test
    void reSaveSameReportDate_findAllReportDates_returnsOnlyOneDate() {
        var sut = new CsvFileIbkrSnapshotRepository(tempDir);
        sut.save(aSnapshot(LocalDate.of(2024, 12, 1)), NOW);
        sut.save(aSnapshot(LocalDate.of(2024, 12, 1)), NOW.plusMinutes(1));

        List<LocalDate> dates = sut.findAllReportDates();

        assertThat(dates).hasSize(1);
        assertThat(dates.get(0)).isEqualTo(LocalDate.of(2024, 12, 1));
    }

    private IbkrSnapshot aSnapshot(LocalDate reportDate) {
        var position = new IbkrPosition(
                "AAPL", "Apple Inc", "STK", "USD",
                new BigDecimal("10"), new BigDecimal("1500.00"), new BigDecimal("170.00"),
                new BigDecimal("1700.00"), new BigDecimal("200.00"), reportDate
        );
        return new IbkrSnapshot(reportDate, List.of(position), List.of());
    }
}
