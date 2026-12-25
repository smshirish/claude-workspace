package com.finance.app.infrastructure.adapter.out.persistence;

import com.finance.app.domain.model.AccountType;
import com.finance.app.domain.model.BankAccount;
import com.finance.app.domain.model.ImportRecord;
import org.junit.jupiter.api.BeforeEach;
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

/** Feature 34 — ImportedAtSnapshots: per-import accounts files. */
class CsvFileAccountRepositoryImportsTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 4);
    private static final LocalDateTime T1 = LocalDateTime.of(2026, 12, 25, 14, 30, 12, 345_000_000);
    private static final LocalDateTime T2 = T1.plusHours(2);

    @TempDir Path dir;

    private CsvFileAccountRepository sut;

    @BeforeEach
    void setUp() {
        sut = new CsvFileAccountRepository(dir.resolve("accounts.csv").toString());
    }

    private static BankAccount acc(String number, String balance, LocalDate asOf) {
        return BankAccount.create("Bank", number, AccountType.SAVINGS, new BigDecimal(balance), "CHF", asOf);
    }

    // T.CAI1 (R2)
    @Test
    void saveSnapshotTwiceSameDate_twoFilesTwoRecords_firstUnchanged() throws IOException {
        sut.saveSnapshot(List.of(acc("A1", "100", DATE)), DATE, T1);
        sut.saveSnapshot(List.of(acc("A1", "999", DATE)), DATE, T2);

        List<ImportRecord> imports = sut.findAllImports();

        assertThat(imports).hasSize(2);
        assertThat(imports.get(0).importedAt()).isEqualTo(T2);
        assertThat(imports.get(1).importedAt()).isEqualTo(T1);
        assertThat(sut.findByImportId(imports.get(1).id())).extracting(BankAccount::balance)
                .usingElementComparator(BigDecimal::compareTo).containsExactly(new BigDecimal("100"));
        assertThat(sut.findByImportId(imports.get(0).id())).extracting(BankAccount::balance)
                .usingElementComparator(BigDecimal::compareTo).containsExactly(new BigDecimal("999"));
        assertThat(Files.exists(dir.resolve("accounts_2026-12-04_20261225T143012345.csv"))).isTrue();
    }

    // T.CAI2 (R1)
    @Test
    void saveSnapshot_recordAndRowsCarryGivenTimestamp() {
        sut.saveSnapshot(List.of(acc("A1", "100", DATE)), DATE, T1);

        ImportRecord r = sut.findAllImports().get(0);

        assertThat(r.date()).isEqualTo(DATE);
        assertThat(r.importedAt()).isEqualTo(T1);
        assertThat(r.id()).isEqualTo("2026-12-04_20261225T143012345");
        assertThat(sut.findByImportId(r.id())).extracting(BankAccount::importedAt).containsExactly(T1);
    }

    // T.CAI3 (R9)
    @Test
    void legacyFile_idIsBareDate_importedAtIsMaxRowImportedAt() throws IOException {
        Files.writeString(dir.resolve("accounts_2026-08-31.csv"),
                "accountId,bankName,accountNumber,accountType,balance,currency,importedAt,asOfDate\n"
                        + "11111111-1111-1111-1111-111111111111,B,N1,SAVINGS,10,CHF,2026-09-01T10:00:00,2026-08-31\n"
                        + "22222222-2222-2222-2222-222222222222,B,N2,SAVINGS,20,CHF,2026-09-01T11:30:00,2026-08-31\n");

        List<ImportRecord> imports = sut.findAllImports();

        assertThat(imports).hasSize(1);
        assertThat(imports.get(0).id()).isEqualTo("2026-08-31");
        assertThat(imports.get(0).date()).isEqualTo(LocalDate.of(2026, 8, 31));
        assertThat(imports.get(0).importedAt()).isEqualTo(LocalDateTime.of(2026, 9, 1, 11, 30));
        assertThat(sut.findByImportId("2026-08-31")).hasSize(2);
    }

    // T.CAI4
    @Test
    void findByImportId_unknownOrMalformed_returnsEmpty() {
        sut.saveSnapshot(List.of(acc("A1", "100", DATE)), DATE, T1);

        assertThat(sut.findByImportId("nope")).isEmpty();
        assertThat(sut.findByImportId("../accounts")).isEmpty();
        assertThat(sut.findByImportId("")).isEmpty();
    }

    // T.CAI5 (R6, R11)
    @Test
    void findByAsOfDate_returnsNewestImportOfThatDate() {
        sut.saveSnapshot(List.of(acc("A1", "100", DATE)), DATE, T1);
        sut.saveSnapshot(List.of(acc("A1", "999", DATE)), DATE, T2);

        assertThat(sut.findByAsOfDate(DATE)).extracting(BankAccount::balance)
                .usingElementComparator(BigDecimal::compareTo).containsExactly(new BigDecimal("999"));
        assertThat(sut.findAllAsOfDates()).containsExactly(DATE);
    }

    // T.CAI6 (R11)
    @Test
    void findLatestPerAccount_usesNewestImportPerDate() {
        sut.saveSnapshot(List.of(acc("A1", "100", DATE)), DATE, T1);
        sut.saveSnapshot(List.of(acc("A1", "999", DATE)), DATE, T2);

        assertThat(sut.findLatestPerAccount()).extracting(BankAccount::balance)
                .usingElementComparator(BigDecimal::compareTo).containsExactly(new BigDecimal("999"));
    }

    // T.CAI7
    @Test
    void sameMillisecondCollision_appendsSuffix_bothListed() {
        sut.saveSnapshot(List.of(acc("A1", "100", DATE)), DATE, T1);
        sut.saveSnapshot(List.of(acc("A1", "200", DATE)), DATE, T1);

        List<ImportRecord> imports = sut.findAllImports();

        assertThat(imports).hasSize(2);
        assertThat(imports).extracting(ImportRecord::id).doesNotHaveDuplicates()
                .contains("2026-12-04_20261225T143012345", "2026-12-04_20261225T143012345-2");
        assertThat(Files.exists(dir.resolve("accounts_2026-12-04_20261225T143012345-2.csv"))).isTrue();
    }

    // T.CAI8 (R13): legacy sorts after known imports
    @Test
    void findAllImports_legacyAfterKnown() throws IOException {
        Files.writeString(dir.resolve("accounts_2026-12-30.csv"),
                "accountId,bankName,accountNumber,accountType,balance,currency,importedAt,asOfDate\n"
                        + "11111111-1111-1111-1111-111111111111,B,N1,SAVINGS,10,CHF,2026-01-01T10:00:00,2026-12-30\n");
        sut.saveSnapshot(List.of(acc("A1", "100", DATE)), DATE, T1);

        List<ImportRecord> imports = sut.findAllImports();

        assertThat(imports).extracting(ImportRecord::date).containsExactly(DATE, LocalDate.of(2026, 12, 30));
    }
}
