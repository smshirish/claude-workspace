package com.finance.app.domain.port.out;

import com.finance.app.domain.model.BankAccount;
import com.finance.app.domain.model.ImportRecord;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface SnapshotAwareAccountRepository extends AccountRepository {
    void saveSnapshot(List<BankAccount> accounts, LocalDate asOfDate);
    void saveSnapshot(List<BankAccount> accounts, LocalDate asOfDate, LocalDateTime importedAt);
    List<BankAccount> findByAsOfDate(LocalDate asOfDate);
    List<LocalDate> findAllAsOfDates();
    List<BankAccount> findLatestPerAccount();
    List<ImportRecord> findAllImports();
    List<BankAccount> findByImportId(String importId);
}
