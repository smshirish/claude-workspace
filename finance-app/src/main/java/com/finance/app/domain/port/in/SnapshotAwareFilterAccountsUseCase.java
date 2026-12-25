package com.finance.app.domain.port.in;

import com.finance.app.domain.model.AccountFilterCriteria;
import com.finance.app.domain.model.BankAccount;

import java.time.LocalDate;
import java.util.List;

public interface SnapshotAwareFilterAccountsUseCase extends FilterAccountsUseCase {
    List<BankAccount> filterAccounts(AccountFilterCriteria criteria, LocalDate asOfDate);
    List<BankAccount> filterAccountsForImport(AccountFilterCriteria criteria, String importId);
}
