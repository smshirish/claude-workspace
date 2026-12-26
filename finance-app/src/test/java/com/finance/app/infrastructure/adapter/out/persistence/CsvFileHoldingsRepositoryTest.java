package com.finance.app.infrastructure.adapter.out.persistence;

import com.finance.app.domain.model.Holding;
import com.finance.app.domain.model.HoldingsImport;
import com.finance.app.domain.model.HoldingsImportRecord;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** #35 PlatformNeutralHoldings: platform-keyed per-import holdings files (R2, R4, R5). */
class CsvFileHoldingsRepositoryTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 4);
    private static final LocalDateTime T1 = LocalDateTime.of(2026, 12, 25, 14, 30, 12, 345_000_000);
    private static final LocalDateTime T2 = T1.plusHours(2);
    private static final String HEADER =
            "symbol,description,assetClass,currency,quantity,costBasis,markPrice,positionValue,unrealisedPnl,reportDate";

    @TempDir Path dir;

    private static HoldingsImport imp(String platform, LocalDate date, String symbol) {
        var h = new Holding(platform, symbol, symbol + " Inc", "STK", "USD", BigDecimal.TEN, BigDecimal.TEN,
                BigDecimal.TEN, BigDecimal.TEN, BigDecimal.ONE, date);
        return new HoldingsImport(platform, date, List.of(h));
    }

    // T.HR1 (R4): file named after platform, today's header, returned id
    @Test
    void saveIbkr_writesPlatformKeyedFile_andReturnsId_loadsWithPlatform() throws IOException {
        var sut = new CsvFileHoldingsRepository(dir);

        String id = sut.save(imp("IBKR", DATE, "AAPL"), T1);

        assertThat(id).isEqualTo("2026-12-04_20261225T143012345");
        Path file = dir.resolve("ibkr-positions-2026-12-04_20261225T143012345.csv");
        assertThat(Files.readAllLines(file)).first().isEqualTo("\"" + HEADER.replace(",", "\",\"") + "\"");
        HoldingsImport loaded = sut.findByImportId(id).orElseThrow();
        assertThat(loaded.platform()).isEqualTo("IBKR");
        assertThat(loaded.reportDate()).isEqualTo(DATE);
        assertThat(loaded.holdings()).hasSize(1);
        assertThat(loaded.holdings().get(0).symbol()).isEqualTo("AAPL");
        assertThat(loaded.holdings()).allSatisfy(h -> assertThat(h.platform()).isEqualTo("IBKR"));
    }

    // T.HR2 (R2): listing gives the platform of each import
    @Test
    void findAllImports_returnsPlatformOfEach_newestFirst() {
        var sut = new CsvFileHoldingsRepository(dir);
        sut.save(imp("IBKR", DATE, "AAPL"), T1);
        sut.save(imp("UBS", DATE, "NESN"), T2);

        List<HoldingsImportRecord> imports = sut.findAllImports();

        assertThat(imports).hasSize(2);
        assertThat(imports.get(0).platform()).isEqualTo("UBS");
        assertThat(imports.get(0).importedAt()).isEqualTo(T2);
        assertThat(imports.get(1).platform()).isEqualTo("IBKR");
        assertThat(imports.get(1).importedAt()).isEqualTo(T1);
        assertThat(imports).extracting(HoldingsImportRecord::date).containsOnly(DATE);
    }

    // T.HR3 (R5): bare-date and stamped legacy files list as IBKR, load by id, stay untouched
    @Test
    void preExistingFiles_listAsIbkr_loadByExistingId_andAreNotModified() throws IOException {
        String bare = "ibkr-positions-2026-12-30.csv";
        String stamped = "ibkr-positions-2026-12-04_20261225T143012345.csv";
        Files.writeString(dir.resolve(bare), HEADER + "\nAAPL,Apple,STK,USD,1,1,1,1,0,2026-12-30\n");
        Files.writeString(dir.resolve(stamped), HEADER + "\nMSFT,Microsoft,STK,USD,2,2,2,2,0,2026-12-04\n");
        byte[] bareBytes = Files.readAllBytes(dir.resolve(bare));
        byte[] stampedBytes = Files.readAllBytes(dir.resolve(stamped));
        var bareTime = Files.getLastModifiedTime(dir.resolve(bare));
        var stampedTime = Files.getLastModifiedTime(dir.resolve(stamped));
        var sut = new CsvFileHoldingsRepository(dir);

        List<HoldingsImportRecord> imports = sut.findAllImports();

        assertThat(imports).extracting(HoldingsImportRecord::id)
                .containsExactlyInAnyOrder("2026-12-30", "2026-12-04_20261225T143012345");
        assertThat(imports).extracting(HoldingsImportRecord::platform).containsOnly("IBKR");
        HoldingsImportRecord legacy = imports.stream().filter(r -> r.id().equals("2026-12-30")).findFirst().orElseThrow();
        assertThat(legacy.importedAt()).isNull();
        assertThat(legacy.date()).isEqualTo(LocalDate.of(2026, 12, 30));
        var a = sut.findByImportId("2026-12-30").orElseThrow();
        assertThat(a.platform()).isEqualTo("IBKR");
        assertThat(a.holdings()).extracting(Holding::symbol).containsExactly("AAPL");
        assertThat(a.holdings()).allSatisfy(h -> assertThat(h.platform()).isEqualTo("IBKR"));
        var b = sut.findByImportId("2026-12-04_20261225T143012345").orElseThrow();
        assertThat(b.holdings()).extracting(Holding::symbol).containsExactly("MSFT");
        assertThat(b.platform()).isEqualTo("IBKR");

        assertThat(Files.readAllBytes(dir.resolve(bare))).isEqualTo(bareBytes);
        assertThat(Files.readAllBytes(dir.resolve(stamped))).isEqualTo(stampedBytes);
        assertThat(Files.getLastModifiedTime(dir.resolve(bare))).isEqualTo(bareTime);
        assertThat(Files.getLastModifiedTime(dir.resolve(stamped))).isEqualTo(stampedTime);
    }

    // T.HR4: neutral storage – another platform's file lists and loads with that platform
    @Test
    void ubsFile_listsAndLoadsWithPlatformUbs() throws IOException {
        Files.writeString(dir.resolve("ubs-positions-2026-12-04.csv"),
                HEADER + "\nNESN,Nestle,STK,CHF,1,1,1,1,0,2026-12-04\n");
        var sut = new CsvFileHoldingsRepository(dir);

        assertThat(sut.findAllImports()).hasSize(1);
        assertThat(sut.findAllImports().get(0).platform()).isEqualTo("UBS");
        assertThat(sut.findAllImports().get(0).id()).isEqualTo("2026-12-04");
        HoldingsImport loaded = sut.findByImportId("2026-12-04").orElseThrow();
        assertThat(loaded.platform()).isEqualTo("UBS");
        assertThat(loaded.holdings()).allSatisfy(h -> assertThat(h.platform()).isEqualTo("UBS"));
    }

    // T.HR5: platform names that do not survive the lower-case file name are rejected
    @Test
    void save_platformNotUpperCaseAlphanumeric_isRejected() {
        var sut = new CsvFileHoldingsRepository(dir);

        assertThatThrownBy(() -> sut.save(imp("Ubs", DATE, "X"), T1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> sut.save(imp("A/B", DATE, "X"), T1)).isInstanceOf(IllegalArgumentException.class);
    }

    // T.HR6: same millisecond → different ids, also across platforms
    @Test
    void sameMillisecond_getDifferentIds_sameAndAcrossPlatforms() {
        var sut = new CsvFileHoldingsRepository(dir);

        String a = sut.save(imp("IBKR", DATE, "AAPL"), T1);
        String b = sut.save(imp("IBKR", DATE, "MSFT"), T1);
        String c = sut.save(imp("UBS", DATE, "NESN"), T1);

        assertThat(List.of(a, b, c)).doesNotHaveDuplicates();
        assertThat(a).isEqualTo("2026-12-04_20261225T143012345");
        assertThat(b).isEqualTo("2026-12-04_20261225T143012345-2");
        assertThat(sut.findAllImports()).hasSize(3);
    }

    // T.HR7: first import stays unchanged when a second one for the same report date is saved
    @Test
    void saveTwiceSameReportDate_twoImports_eachKeepsItsHoldings() {
        var sut = new CsvFileHoldingsRepository(dir);
        sut.save(imp("IBKR", DATE, "AAPL"), T1);
        sut.save(imp("IBKR", DATE, "MSFT"), T2);

        List<HoldingsImportRecord> imports = sut.findAllImports();

        assertThat(imports).hasSize(2);
        assertThat(sut.findByImportId(imports.get(1).id()).orElseThrow().holdings())
                .extracting(Holding::symbol).containsExactly("AAPL");
        assertThat(sut.findByImportId(imports.get(0).id()).orElseThrow().holdings())
                .extracting(Holding::symbol).containsExactly("MSFT");
    }

    // T.HR8: default import is the latest report date even if an older date was imported later
    @Test
    void findLatest_latestDateEvenIfOlderDateImportedLater() {
        var sut = new CsvFileHoldingsRepository(dir);
        sut.save(imp("IBKR", DATE, "AAPL"), T1);
        sut.save(imp("IBKR", DATE.minusDays(10), "OLD"), T2);

        assertThat(sut.findLatest().orElseThrow().reportDate()).isEqualTo(DATE);
        assertThat(sut.findLatest().orElseThrow().holdings()).extracting(Holding::symbol).containsExactly("AAPL");
    }

    // T.HR9: same report date twice → newest import
    @Test
    void findLatest_sameDateTwice_newestImport() {
        var sut = new CsvFileHoldingsRepository(dir);
        sut.save(imp("IBKR", DATE, "AAPL"), T1);
        sut.save(imp("IBKR", DATE, "MSFT"), T2);

        assertThat(sut.findLatest().orElseThrow().holdings()).extracting(Holding::symbol).containsExactly("MSFT");
    }

    // T.HR10: legacy bare-date file is listed after known stamped imports
    @Test
    void legacyFile_listedAfterStampedImport() throws IOException {
        Files.writeString(dir.resolve("ibkr-positions-2026-12-30.csv"),
                HEADER + "\nAAPL,Apple,STK,USD,1,1,1,1,0,2026-12-30\n");
        var sut = new CsvFileHoldingsRepository(dir);
        sut.save(imp("IBKR", DATE, "MSFT"), T1);

        List<HoldingsImportRecord> imports = sut.findAllImports();

        assertThat(imports).hasSize(2);
        assertThat(imports.get(0).importedAt()).isEqualTo(T1);
        assertThat(imports.get(1).id()).isEqualTo("2026-12-30");
    }

    // T.HR11: a row without reportDate falls back to the date of the file
    @Test
    void row_withoutReportDate_fallsBackToFileDate() throws IOException {
        Files.writeString(dir.resolve("ibkr-positions-2026-12-04.csv"),
                HEADER + "\nAAPL,Apple,STK,USD,1,1,1,1,0,\n");
        var sut = new CsvFileHoldingsRepository(dir);

        var loaded = sut.findByImportId("2026-12-04").orElseThrow();

        assertThat(loaded.holdings().get(0).reportDate()).isEqualTo(DATE);
    }

    // T.HR12
    @Test
    void findByImportId_unknownOrMalformed_isEmpty() {
        var sut = new CsvFileHoldingsRepository(dir);
        sut.save(imp("IBKR", DATE, "AAPL"), T1);

        assertThat(sut.findByImportId("nope")).isEmpty();
        assertThat(sut.findByImportId("../../etc/passwd")).isEmpty();
        assertThat(sut.findByImportId("")).isEmpty();
    }

    // T.HR13
    @Test
    void emptyStore_noImports_noLatest() {
        var sut = new CsvFileHoldingsRepository(dir);

        assertThat(sut.findAllImports()).isEmpty();
        assertThat(sut.findLatest()).isEmpty();
    }
}
