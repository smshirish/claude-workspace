package com.finance.app.application.service;

import com.finance.app.domain.model.AccountFilterCriteria;
import com.finance.app.domain.model.AccountSortCriteria;
import com.finance.app.domain.model.AccountType;
import com.finance.app.domain.model.BankAccount;
import com.finance.app.domain.port.in.GetSnapshotDatesUseCase;
import com.finance.app.domain.port.in.SnapshotAwareFilterAccountsUseCase;
import com.finance.app.domain.port.in.SnapshotAwareGetAllAccountsUseCase;
import com.finance.app.domain.port.out.SnapshotAwareAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.BDDMockito.*;

/**
 * Failing tests for Feature E — AsOfDateVersioning (plan §4, AccountApplicationServiceSnapshotTest).
 *
 * RUNTIME FAILURE EXPECTED until:
 *  - getAllAccounts(criteria, asOfDate) overload added to AccountApplicationService
 *  - filterAccounts(criteria, asOfDate) overload added to AccountApplicationService
 *  - AccountApplicationService implements GetSnapshotDatesUseCase
 */
@ExtendWith(MockitoExtension.class)
class AccountApplicationServiceSnapshotTest {

    @Mock private SnapshotAwareAccountRepository snapshotRepository;

    private AccountApplicationService sut;

    private static final LocalDate AUG_31 = LocalDate.of(2026, 8, 31);
    private static final LocalDate SEP_30 = LocalDate.of(2026, 9, 30);

    @BeforeEach
    void setUp() {
        sut = new AccountApplicationService(snapshotRepository);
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

    // T.AAS34-1 (feature 34, R5, R8): getAllAccountsForImport reads findByImportId, applies sort
    @Test
    void getAllAccountsForImport_readsByImportId_sorted() {
        var a1 = BankAccount.create("Chase", "000111222", AccountType.SAVINGS, new BigDecimal("200.00"), "USD");
        var a2 = BankAccount.create("Ally", "666777888", AccountType.SAVINGS, new BigDecimal("100.00"), "USD");
        given(snapshotRepository.findByImportId("imp-1")).willReturn(List.of(a1, a2));

        var result = sut.getAllAccountsForImport(AccountSortCriteria.DEFAULT, "imp-1");

        assertThat(result).extracting(BankAccount::balance)
                .containsExactly(new BigDecimal("100.00"), new BigDecimal("200.00"));
    }

    // T.AAS34-2: filterAccountsForImport reads findByImportId, applies filter
    @Test
    void filterAccountsForImport_readsByImportId_filtered() {
        var chase = BankAccount.create("Chase", "000111222", AccountType.SAVINGS, new BigDecimal("500.00"), "USD");
        var ally = BankAccount.create("Ally", "666777888", AccountType.SAVINGS, new BigDecimal("800.00"), "USD");
        given(snapshotRepository.findByImportId("imp-1")).willReturn(List.of(chase, ally));

        var result = sut.filterAccountsForImport(new AccountFilterCriteria("Chase", null, null), "imp-1");

        assertThat(result).extracting(BankAccount::bankName).containsExactly("Chase");
    }

    // T.AAS34-3 (R5): getAccountImports delegates to findAllImports
    @Test
    void getAccountImports_delegatesToRepository() {
        var r = new com.finance.app.domain.model.ImportRecord("imp-1", AUG_31, java.time.LocalDateTime.of(2026, 9, 1, 10, 0));
        given(snapshotRepository.findAllImports()).willReturn(List.of(r));

        var result = ((com.finance.app.domain.port.in.GetAccountImportsUseCase) sut).getAccountImports();

        assertThat(result).containsExactly(r);
    }
}
