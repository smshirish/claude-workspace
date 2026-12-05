package com.finance.app.application.service;

import com.finance.app.domain.exception.AccountImportException;
import com.finance.app.domain.model.AccountFilterCriteria;
import com.finance.app.domain.model.AccountSortCriteria;
import com.finance.app.domain.model.AccountType;
import com.finance.app.domain.model.BankAccount;
import com.finance.app.domain.port.in.GetSnapshotDatesUseCase;
import com.finance.app.domain.port.in.ImportAccountsUseCase.ImportAccountsCommand;
import com.finance.app.domain.port.in.ImportResult;
import com.finance.app.domain.port.in.SnapshotAwareFilterAccountsUseCase;
import com.finance.app.domain.port.in.SnapshotAwareGetAllAccountsUseCase;
import com.finance.app.domain.port.out.AccountFileParser;
import com.finance.app.domain.port.out.SnapshotAwareAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.BDDMockito.*;

/**
 * Failing tests for Feature E — AsOfDateVersioning (plan §4, AccountApplicationServiceSnapshotTest).
 *
 * RUNTIME FAILURE EXPECTED until:
 *  - importAccounts() changed to return ImportResult and call saveSnapshot() instead of deleteAll()+saveAll()
 *  - Mixed/null asOfDate validation added to importAccounts()
 *  - getAllAccounts(criteria, asOfDate) overload added to AccountApplicationService
 *  - filterAccounts(criteria, asOfDate) overload added to AccountApplicationService
 *  - AccountApplicationService implements GetSnapshotDatesUseCase
 */
@ExtendWith(MockitoExtension.class)
class AccountApplicationServiceSnapshotTest {

    @Mock private AccountFileParser parser;
    @Mock private SnapshotAwareAccountRepository snapshotRepository;

    private AccountApplicationService sut;

    private static final LocalDate AUG_31 = LocalDate.of(2026, 8, 31);
    private static final LocalDate SEP_30 = LocalDate.of(2026, 9, 30);

    @BeforeEach
    void setUp() {
        sut = new AccountApplicationService(parser, snapshotRepository);
    }

    // S-1: 3 accounts all same asOfDate → ImportResult(3, 2026-08-31); saveSnapshot called once
    @Test
    void importAccounts_allRowsSameAsOfDate_callsSaveSnapshotAndReturnsImportResult() {
        var accounts = List.of(
                BankAccount.create("Chase",  "000111222", AccountType.SAVINGS,  new BigDecimal("500.00"), "USD", AUG_31),
                BankAccount.create("Chase",  "333444555", AccountType.CHECKING, new BigDecimal("200.00"), "USD", AUG_31),
                BankAccount.create("Ally",   "666777888", AccountType.SAVINGS,  new BigDecimal("800.00"), "USD", AUG_31)
        );
        given(parser.parse(any(), anyString())).willReturn(accounts);

        Object result = sut.importAccounts(aCommand());

        then(snapshotRepository).should().saveSnapshot(accounts, AUG_31);
        then(snapshotRepository).should(never()).deleteAll();
        then(snapshotRepository).should(never()).saveAll(any());
        assertThat(result).isInstanceOf(ImportResult.class);
        ImportResult importResult = (ImportResult) result;
        assertThat(importResult.accountCount()).isEqualTo(3);
        assertThat(importResult.asOfDate()).isEqualTo(AUG_31);
    }

    // S-2: row 1 asOfDate=2026-08-31, row 2 asOfDate=2026-09-30 → AccountImportException
    @Test
    void importAccounts_mixedAsOfDates_throwsAccountImportException() {
        var accounts = List.of(
                BankAccount.create("Chase", "000111222", AccountType.SAVINGS,  new BigDecimal("500.00"), "USD", AUG_31),
                BankAccount.create("Ally",  "666777888", AccountType.SAVINGS,  new BigDecimal("800.00"), "USD", SEP_30)
        );
        given(parser.parse(any(), anyString())).willReturn(accounts);

        assertThatThrownBy(() -> sut.importAccounts(aCommand()))
                .isInstanceOf(AccountImportException.class)
                .hasMessageContaining("same asOfDate");
    }

    // S-3: 1 account with null asOfDate → AccountImportException
    @Test
    void importAccounts_nullAsOfDate_throwsAccountImportException() {
        var accounts = List.of(
                BankAccount.create("Chase", "000111222", AccountType.SAVINGS, new BigDecimal("500.00"), "USD")
        );
        given(parser.parse(any(), anyString())).willReturn(accounts);

        assertThatThrownBy(() -> sut.importAccounts(aCommand()))
                .isInstanceOf(AccountImportException.class);
    }

    // S-4: getAllAccounts(DEFAULT, 2026-08-31) → 2 accounts sorted by balance ASC
    @Test
    void getAllAccounts_withAsOfDate_returnsSortedAccountsFromSnapshot() {
        var account1 = BankAccount.create("Chase", "000111222", AccountType.SAVINGS,  new BigDecimal("200.00"), "USD");
        var account2 = BankAccount.create("Ally",  "666777888", AccountType.SAVINGS,  new BigDecimal("100.00"), "USD");
        given(snapshotRepository.findByAsOfDate(AUG_31)).willReturn(List.of(account1, account2));

        var result = ((SnapshotAwareGetAllAccountsUseCase) sut)
                .getAllAccounts(AccountSortCriteria.DEFAULT, AUG_31);

        assertThat(result).extracting(BankAccount::balance)
                .containsExactly(new BigDecimal("100.00"), new BigDecimal("200.00"));
    }

    // S-5: filterAccounts(bankName="Chase", 2026-08-31) → 2 Chase accounts from that snapshot
    @Test
    void filterAccounts_withAsOfDate_returnsFilteredAccountsFromSnapshot() {
        var chase1 = BankAccount.create("Chase", "000111222", AccountType.SAVINGS,  new BigDecimal("500.00"), "USD");
        var chase2 = BankAccount.create("Chase", "333444555", AccountType.CHECKING, new BigDecimal("200.00"), "USD");
        var ally   = BankAccount.create("Ally",  "666777888", AccountType.SAVINGS,  new BigDecimal("800.00"), "USD");
        given(snapshotRepository.findByAsOfDate(AUG_31)).willReturn(List.of(chase1, chase2, ally));

        var result = ((SnapshotAwareFilterAccountsUseCase) sut)
                .filterAccounts(new AccountFilterCriteria("Chase", null, null), AUG_31);

        assertThat(result).extracting(BankAccount::bankName).containsOnly("Chase");
        assertThat(result).hasSize(2);
    }

    // S-6: getSnapshotDates() delegates to repository.findAllAsOfDates()
    @Test
    void getSnapshotDates_returnsAllDatesFromRepository() {
        given(snapshotRepository.findAllAsOfDates()).willReturn(List.of(SEP_30, AUG_31));

        var result = ((GetSnapshotDatesUseCase) sut).getSnapshotDates();

        assertThat(result).containsExactly(SEP_30, AUG_31);
    }

    private ImportAccountsCommand aCommand() {
        return new ImportAccountsCommand(new ByteArrayInputStream(new byte[0]), "accounts.csv");
    }
}
