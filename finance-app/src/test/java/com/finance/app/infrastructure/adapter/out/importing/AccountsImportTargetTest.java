package com.finance.app.infrastructure.adapter.out.importing;

import com.finance.app.domain.exception.AccountImportException;
import com.finance.app.domain.model.AccountType;
import com.finance.app.domain.model.BankAccount;
import com.finance.app.domain.model.importing.AccountImport;
import com.finance.app.domain.model.importing.ImportDataType;
import com.finance.app.domain.port.out.AnonymisationMappingRepository;
import com.finance.app.domain.port.out.SnapshotAwareAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccountsImportTargetTest {

    private static final LocalDate DATE = LocalDate.of(2026, 10, 10);

    @Mock SnapshotAwareAccountRepository snapshotRepo;
    @Mock AnonymisationMappingRepository mappingRepo;

    private AccountsImportTarget sut;

    @BeforeEach
    void setUp() { sut = new AccountsImportTarget(snapshotRepo, mappingRepo, CLOCK); }

    private static final java.time.Clock CLOCK = java.time.Clock.fixed(
            java.time.Instant.parse("2026-12-25T14:30:12.345678900Z"), java.time.ZoneOffset.UTC);
    private static final java.time.LocalDateTime NOW =
            java.time.LocalDateTime.of(2026, 12, 25, 14, 30, 12, 345_000_000);

    private static AccountImport raw(int n) {
        List<BankAccount> accounts = new ArrayList<>();
        for (int i = 1; i <= n; i++) {
            accounts.add(BankAccount.create("B", "REAL-" + i, AccountType.SAVINGS, BigDecimal.TEN, "CHF", DATE));
        }
        return new AccountImport(DATE, accounts, true);
    }

    @SuppressWarnings("unchecked")
    private List<BankAccount> savedSnapshot() {
        ArgumentCaptor<List<BankAccount>> c = ArgumentCaptor.forClass(List.class);
        verify(snapshotRepo).saveSnapshot(c.capture(), eq(DATE), eq(NOW));
        return c.getValue();
    }

    // T.AIT1
    @Test
    void dataType_isAccounts() {
        assertThat(sut.dataType()).isEqualTo(ImportDataType.valueOf("ACCOUNTS"));
    }

    // T.AIT2
    @Test
    @SuppressWarnings("unchecked")
    void raw_emptyMapping_savesMappingThenAnonSnapshot() {
        given(mappingRepo.load()).willReturn(Map.of());

        sut.save(raw(19));

        ArgumentCaptor<Map<String, String>> m = ArgumentCaptor.forClass(Map.class);
        InOrder order = inOrder(mappingRepo, snapshotRepo);
        order.verify(mappingRepo).save(m.capture());
        order.verify(snapshotRepo).saveSnapshot(any(), eq(DATE), eq(NOW));
        assertThat(m.getValue()).hasSize(19);
        assertThat(savedSnapshot()).hasSize(19)
                .allSatisfy(a -> assertThat(a.accountNumber()).matches("ANON-\\d{4}"));
    }

    // T.AIT3
    @Test
    void raw_allKnown_noMappingSave_snapshotUsesKnownIds() {
        given(mappingRepo.load()).willReturn(Map.of("ANON-0005", "REAL-1", "ANON-0006", "REAL-2"));

        sut.save(raw(2));

        verify(mappingRepo, never()).save(any());
        assertThat(savedSnapshot()).extracting(BankAccount::accountNumber)
                .containsExactly("ANON-0005", "ANON-0006");
    }

    // T.AIT4
    @Test
    @SuppressWarnings("unchecked")
    void raw_oneNewNumber_keepsOldEntriesAddsMaxPlusOne() {
        given(mappingRepo.load()).willReturn(Map.of("ANON-0001", "REAL-1", "ANON-0002", "REAL-2"));

        sut.save(raw(3));

        ArgumentCaptor<Map<String, String>> m = ArgumentCaptor.forClass(Map.class);
        verify(mappingRepo).save(m.capture());
        assertThat(m.getValue()).containsEntry("ANON-0001", "REAL-1").containsEntry("ANON-0002", "REAL-2")
                .containsEntry("ANON-0003", "REAL-3").hasSize(3);
    }

    // T.AIT5
    @Test
    void raw_loadThrows_propagatesNothingWritten() {
        given(mappingRepo.load()).willThrow(new AccountImportException("unreadable"));

        assertThatThrownBy(() -> sut.save(raw(1))).isInstanceOf(AccountImportException.class);

        verify(mappingRepo, never()).save(any());
        verifyNoInteractions(snapshotRepo);
    }

    // T.AIT6
    @Test
    void raw_invalidKeyInMapping_throwsNothingWritten() {
        given(mappingRepo.load()).willReturn(Map.of("BAD", "x"));

        assertThatThrownBy(() -> sut.save(raw(1))).isInstanceOf(AccountImportException.class);

        verify(mappingRepo, never()).save(any());
        verifyNoInteractions(snapshotRepo);
    }

    // T.AIT7
    @Test
    void raw_mappingSaveThrows_noSnapshot() {
        given(mappingRepo.load()).willReturn(Map.of());
        doThrow(new AccountImportException("disk full")).when(mappingRepo).save(any());

        assertThatThrownBy(() -> sut.save(raw(1))).isInstanceOf(AccountImportException.class);

        verifyNoInteractions(snapshotRepo);
    }

    // T.AIT8
    @Test
    void raw_snapshotSaveThrows_restoresPreviousMapping() {
        Map<String, String> before = Map.of("ANON-0001", "REAL-1");
        given(mappingRepo.load()).willReturn(before);
        doThrow(new RuntimeException("io")).when(snapshotRepo).saveSnapshot(any(), any(), any());

        assertThatThrownBy(() -> sut.save(raw(2))).isInstanceOf(AccountImportException.class)
                .hasMessageContaining("Could not save account snapshot");

        verify(mappingRepo).save(before);
    }

    // T.AIT9
    @Test
    void financeAppFormat_savesAsGiven_mappingUntouched() {
        var accounts = List.of(BankAccount.create("B", "NL91", AccountType.SAVINGS, BigDecimal.ONE, "CHF", DATE));

        sut.save(new AccountImport(DATE, accounts, false));

        assertThat(savedSnapshot()).extracting(BankAccount::accountNumber).containsExactly("NL91");
        verifyNoInteractions(mappingRepo);
    }

    // T.AIT10 (feature 34, R1): rows stamped with the clock time, anonymised path
    @Test
    void raw_rowsStampedWithClockTime() {
        given(mappingRepo.load()).willReturn(Map.of());

        sut.save(raw(2));

        assertThat(savedSnapshot()).extracting(BankAccount::importedAt).containsOnly(NOW);
    }

    // T.AIT11 (feature 34, R1): rows stamped with the clock time, plain path
    @Test
    void financeAppFormat_rowsStampedWithClockTime() {
        var accounts = List.of(BankAccount.create("B", "NL91", AccountType.SAVINGS, BigDecimal.ONE, "CHF", DATE));

        sut.save(new AccountImport(DATE, accounts, false));

        assertThat(savedSnapshot()).extracting(BankAccount::importedAt).containsOnly(NOW);
    }
}
