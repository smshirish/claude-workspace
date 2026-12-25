package com.finance.app.infrastructure.adapter.out.persistence;

import com.finance.app.domain.model.AccountType;
import com.finance.app.domain.model.BankAccount;
import com.finance.app.domain.port.out.SnapshotAwareAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

/**
 * Failing integration tests for Feature E — AsOfDateVersioning (plan §4, CsvFileAccountRepositorySnapshotTest).
 *
 * RUNTIME FAILURE EXPECTED until CsvFileAccountRepository implements SnapshotAwareAccountRepository:
 *   saveSnapshot(List<BankAccount>, LocalDate)
 *   findByAsOfDate(LocalDate)
 *   findAllAsOfDates()
 *
 * Each test casts CsvFileAccountRepository to SnapshotAwareAccountRepository. The cast throws
 * ClassCastException until the production implementation lands.
 */
class CsvFileAccountRepositorySnapshotTest {

    private static final java.time.LocalDateTime NOW = java.time.LocalDateTime.of(2026, 12, 25, 14, 30, 12, 345_000_000);

    @TempDir
    Path tempDir;

    CsvFileAccountRepository sut;

    @BeforeEach
    void setUp() {
        sut = new CsvFileAccountRepository(tempDir.resolve("accounts.csv").toString());
    }

    // P-1: saveSnapshot(2 accounts, 2026-08-31) then findByAsOfDate(2026-08-31) → 2 accounts; file exists
    @Test
    void saveSnapshot_andFindByAsOfDate_roundTripsAccounts() {
        var date = LocalDate.of(2026, 8, 31);
        var accounts = List.of(
                BankAccount.create("Chase", "000111222", AccountType.SAVINGS,  new BigDecimal("500.00"), "USD", date),
                BankAccount.create("Ally",  "666777888", AccountType.CHECKING, new BigDecimal("100.00"), "USD", date)
        );

        SnapshotAwareAccountRepository repo = (SnapshotAwareAccountRepository) sut;
        repo.saveSnapshot(accounts, date, NOW);

        var loaded = repo.findByAsOfDate(date);
        assertThat(loaded).hasSize(2);
        assertThat(Files.exists(tempDir.resolve("accounts_2026-08-31_20261225T143012345.csv"))).isTrue();
    }

    // P-2 (feature 34): same date twice → no replace; findByAsOfDate returns the most recent import
    @Test
    void saveSnapshot_reimportSameDate_findByAsOfDateReturnsNewestImport() {
        var date = LocalDate.of(2026, 8, 31);
        var first = List.of(
                BankAccount.create("Chase", "000111222", AccountType.SAVINGS, new BigDecimal("500.00"), "USD", date),
                BankAccount.create("Ally",  "666777888", AccountType.SAVINGS, new BigDecimal("800.00"), "USD", date),
                BankAccount.create("BOFA",  "999888777", AccountType.CHECKING, new BigDecimal("150.00"), "USD", date)
        );
        var second = List.of(
                BankAccount.create("Chase", "000111222", AccountType.SAVINGS, new BigDecimal("500.00"), "USD", date),
                BankAccount.create("Ally",  "666777888", AccountType.SAVINGS, new BigDecimal("800.00"), "USD", date)
        );

        SnapshotAwareAccountRepository repo = (SnapshotAwareAccountRepository) sut;
        repo.saveSnapshot(first, date, NOW);
        repo.saveSnapshot(second, date, NOW.plusHours(1));

        assertThat(repo.findByAsOfDate(date)).hasSize(2);
    }

    // P-3: saveSnapshot(A, 2026-08-31) + saveSnapshot(B, 2026-09-30) → findAllAsOfDates returns [2026-09-30, 2026-08-31]
    @Test
    void saveSnapshot_twoDates_findAllAsOfDatesReturnsBothDescending() {
        var aug31 = LocalDate.of(2026, 8, 31);
        var sep30 = LocalDate.of(2026, 9, 30);
        var accountsA = List.of(BankAccount.create("Chase", "000111222", AccountType.SAVINGS, new BigDecimal("500.00"), "USD", aug31));
        var accountsB = List.of(BankAccount.create("Ally",  "666777888", AccountType.SAVINGS, new BigDecimal("800.00"), "USD", sep30));

        SnapshotAwareAccountRepository repo = (SnapshotAwareAccountRepository) sut;
        repo.saveSnapshot(accountsA, aug31, NOW);
        repo.saveSnapshot(accountsB, sep30, NOW.plusHours(1));

        var dates = repo.findAllAsOfDates();
        assertThat(dates).containsExactly(sep30, aug31);
    }

    // P-4: findByAsOfDate(2026-01-01) with no matching file → empty list; no exception
    @Test
    void findByAsOfDate_noMatchingFile_returnsEmptyList() {
        SnapshotAwareAccountRepository repo = (SnapshotAwareAccountRepository) sut;

        assertThat(repo.findByAsOfDate(LocalDate.of(2026, 1, 1))).isEmpty();
    }

    // P-5: findAllAsOfDates() with no snapshot files → empty list
    @Test
    void findAllAsOfDates_noSnapshotFiles_returnsEmptyList() {
        SnapshotAwareAccountRepository repo = (SnapshotAwareAccountRepository) sut;

        assertThat(repo.findAllAsOfDates()).isEmpty();
    }

    // P-6: saveAll/findAll/deleteAll on accounts.csv unchanged; findAllAsOfDates() returns empty
    @Test
    void legacyMethods_unaffectedBySnapshotMethods() throws Exception {
        var accounts = List.of(
                BankAccount.create("ING", "ACC1", AccountType.CHECKING, BigDecimal.ONE, "EUR")
        );
        sut.saveAll(accounts);
        assertThat(sut.findAll()).hasSize(1);
        assertThat(Files.exists(tempDir.resolve("accounts.csv"))).isTrue();

        SnapshotAwareAccountRepository repo = (SnapshotAwareAccountRepository) sut;
        assertThat(repo.findAllAsOfDates()).isEmpty();

        sut.deleteAll();
        assertThat(sut.findAll()).isEmpty();
    }
}
