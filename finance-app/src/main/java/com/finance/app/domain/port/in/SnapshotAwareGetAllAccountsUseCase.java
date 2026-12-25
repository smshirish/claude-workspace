package com.finance.app.domain.port.in;

import com.finance.app.domain.model.AccountSortCriteria;
import com.finance.app.domain.model.BankAccount;

import java.time.LocalDate;
import java.util.List;

public interface SnapshotAwareGetAllAccountsUseCase extends GetAllAccountsUseCase {
    List<BankAccount> getAllAccounts(AccountSortCriteria criteria, LocalDate asOfDate);
    List<BankAccount> getAllAccountsForImport(AccountSortCriteria sort, String importId);
}
