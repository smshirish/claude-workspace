package com.finance.app.infrastructure.adapter.out.persistence;

import com.finance.app.domain.model.ImportRecord;
import com.finance.app.domain.model.IbkrPosition;
import com.finance.app.domain.model.IbkrSnapshot;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Feature 34 — ImportedAtSnapshots: per-import portfolio files. */
class CsvFileIbkrSnapshotRepositoryImportsTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 4);
    private static final LocalDateTime T1 = LocalDateTime.of(2026, 12, 25, 14, 30, 12, 345_000_000);
    private static final LocalDateTime T2 = T1.plusHours(2);

    @TempDir Path dir;

    private static IbkrSnapshot snap(LocalDate date, String symbol) {
        var p = new IbkrPosition(symbol, symbol, "STK", "USD", BigDecimal.TEN, BigDecimal.TEN,
                BigDecimal.TEN, BigDecimal.TEN, BigDecimal.ONE, date);
        return new IbkrSnapshot(date, List.of(p), List.of());
    }

    // T.CII1 (R2)
    @Test
    void saveTwiceSameReportDate_twoImports_firstHoldingsUnchanged() {
        var sut = new CsvFileIbkrSnapshotRepository(dir);
        sut.save(snap(DATE, "AAPL"), T1);
        sut.save(snap(DATE, "MSFT"), T2);

        List<ImportRecord> imports = sut.findAllImports();

        assertThat(imports).hasSize(2);
        assertThat(imports.get(0).importedAt()).isEqualTo(T2);
        assertThat(imports.get(1).importedAt()).isEqualTo(T1);
        assertThat(sut.findByImportId(imports.get(1).id()).orElseThrow().positions())
                .extracting(IbkrPosition::symbol).containsExactly("AAPL");
        assertThat(sut.findByImportId(imports.get(0).id()).orElseThrow().positions())
                .extracting(IbkrPosition::symbol).containsExactly("MSFT");
        assertThat(sut.findAllReportDates()).containsExactly(DATE);
        assertThat(Files.exists(dir.resolve("ibkr-positions-2026-12-04_20261225T143012345.csv"))).isTrue();
        assertThat(Files.exists(dir.resolve("ibkr-trades-2026-12-04_20261225T143012345.csv"))).isTrue();
    }

    // T.CII2 (R9, R13)
    @Test
    void legacyFile_bareDateId_importedAtNull_listedAfterKnown() throws IOException {
        Files.writeString(dir.resolve("ibkr-positions-2026-12-30.csv"),
                "symbol,description,assetClass,currency,quantity,costBasis,markPrice,positionValue,unrealisedPnl,reportDate\n"
                        + "AAPL,Apple,STK,USD,1,1,1,1,0,2026-12-30\n");
        var sut = new CsvFileIbkrSnapshotRepository(dir);
        sut.save(snap(DATE, "MSFT"), T1);

        List<ImportRecord> imports = sut.findAllImports();

        assertThat(imports).hasSize(2);
        assertThat(imports.get(0).importedAt()).isEqualTo(T1);
        assertThat(imports.get(1).id()).isEqualTo("2026-12-30");
        assertThat(imports.get(1).importedAt()).isNull();
        assertThat(imports.get(1).date()).isEqualTo(LocalDate.of(2026, 12, 30));
        assertThat(sut.findByImportId("2026-12-30").orElseThrow().positions()).hasSize(1);
    }

    // T.CII3 (R6)
    @Test
    void findLatest_isDefaultImport_latestDateEvenIfOlderDateImportedLater() {
        var sut = new CsvFileIbkrSnapshotRepository(dir);
        sut.save(snap(DATE, "AAPL"), T1);
        sut.save(snap(DATE.minusDays(10), "OLD"), T2);

        assertThat(sut.findLatest().orElseThrow().reportDate()).isEqualTo(DATE);
        assertThat(sut.findLatest().orElseThrow().positions()).extracting(IbkrPosition::symbol)
                .containsExactly("AAPL");
    }

    // T.CII4 (R6)
    @Test
    void findLatest_sameDateTwice_newestImport() {
        var sut = new CsvFileIbkrSnapshotRepository(dir);
        sut.save(snap(DATE, "AAPL"), T1);
        sut.save(snap(DATE, "MSFT"), T2);

        assertThat(sut.findLatest().orElseThrow().positions()).extracting(IbkrPosition::symbol)
                .containsExactly("MSFT");
    }

    // T.CII5 (R10)
    @Test
    void findByImportId_unknownOrMalformed_isEmpty() {
        var sut = new CsvFileIbkrSnapshotRepository(dir);
        sut.save(snap(DATE, "AAPL"), T1);

        assertThat(sut.findByImportId("nope")).isEmpty();
        assertThat(sut.findByImportId("../../etc/passwd")).isEmpty();
        assertThat(sut.findByImportId("")).isEmpty();
    }

    // T.CII6
    @Test
    void sameMillisecondCollision_appendsSuffix_bothListed() {
        var sut = new CsvFileIbkrSnapshotRepository(dir);
        sut.save(snap(DATE, "AAPL"), T1);
        sut.save(snap(DATE, "MSFT"), T1);

        assertThat(sut.findAllImports()).extracting(ImportRecord::id)
                .containsExactlyInAnyOrder("2026-12-04_20261225T143012345", "2026-12-04_20261225T143012345-2");
    }

    // T.CII7: empty store
    @Test
    void emptyStore_noImports_noLatest() {
        var sut = new CsvFileIbkrSnapshotRepository(dir);

        assertThat(sut.findAllImports()).isEmpty();
        assertThat(sut.findLatest()).isEmpty();
    }
}
