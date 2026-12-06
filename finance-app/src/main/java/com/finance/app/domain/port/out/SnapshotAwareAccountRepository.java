package com.finance.app.domain.port.out;

import com.finance.app.domain.model.BankAccount;

import java.time.LocalDate;
import java.util.List;

public interface SnapshotAwareAccountRepository extends AccountRepository {
    void saveSnapshot(List<BankAccount> accounts, LocalDate asOfDate);
    List<BankAccount> findByAsOfDate(LocalDate asOfDate);
    List<LocalDate> findAllAsOfDates();
    List<BankAccount> findLatestPerAccount();
}
