package com.finance.app.application.service;

import com.finance.app.domain.model.AccountFilterCriteria;
import com.finance.app.domain.model.AccountSortCriteria;
import com.finance.app.domain.model.BankAccount;
import com.finance.app.domain.model.ImportRecord;
import com.finance.app.domain.model.SortDirection;
import com.finance.app.domain.port.in.FilterAccountsUseCase;
import com.finance.app.domain.port.in.GetAccountImportsUseCase;
import com.finance.app.domain.port.in.GetAllAccountsUseCase;
import com.finance.app.domain.port.in.GetSnapshotDatesUseCase;
import com.finance.app.domain.port.in.SnapshotAwareFilterAccountsUseCase;
import com.finance.app.domain.port.in.SnapshotAwareGetAllAccountsUseCase;
import com.finance.app.domain.port.out.AccountRepository;
import com.finance.app.domain.port.out.SnapshotAwareAccountRepository;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public class AccountApplicationService
        implements GetAllAccountsUseCase, FilterAccountsUseCase,
                   SnapshotAwareGetAllAccountsUseCase, SnapshotAwareFilterAccountsUseCase,
                   GetAccountImportsUseCase,
                   GetSnapshotDatesUseCase {

    private final AccountRepository repository;

    public AccountApplicationService(AccountRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }


    @Override
    public List<BankAccount> getAllAccounts(AccountSortCriteria criteria) {
        return sortAccounts(repository.findAll(), criteria);
    }

    @Override
    public List<BankAccount> getAllAccounts(AccountSortCriteria criteria, LocalDate asOfDate) {
        if (repository instanceof SnapshotAwareAccountRepository snapshotRepo) {
            return sortAccounts(snapshotRepo.findByAsOfDate(asOfDate), criteria);
        }
        return sortAccounts(repository.findAll(), criteria);
    }

    @Override
    public List<BankAccount> filterAccounts(AccountFilterCriteria criteria) {
        return applyFilter(repository.findAll(), criteria);
    }

    @Override
    public List<BankAccount> filterAccounts(AccountFilterCriteria criteria, LocalDate asOfDate) {
        if (repository instanceof SnapshotAwareAccountRepository snapshotRepo) {
            return applyFilter(snapshotRepo.findByAsOfDate(asOfDate), criteria);
        }
        return applyFilter(repository.findAll(), criteria);
    }

    @Override
    public List<LocalDate> getSnapshotDates() {
        if (repository instanceof SnapshotAwareAccountRepository snapshotRepo) {
            return snapshotRepo.findAllAsOfDates();
        }
        return List.of();
    }

    private List<BankAccount> sortAccounts(List<BankAccount> accounts, AccountSortCriteria criteria) {
        Comparator<BankAccount> comparator = switch (criteria.field()) {
            case BANK_NAME    -> Comparator.comparing(BankAccount::bankName);
            case BALANCE      -> Comparator.comparing(BankAccount::balance);
            case ACCOUNT_TYPE -> Comparator.comparing(a -> a.accountType().name());
        };
        if (criteria.direction() == SortDirection.DESC) {
            comparator = comparator.reversed();
        }
        return accounts.stream().sorted(comparator).toList();
    }

    private List<BankAccount> applyFilter(List<BankAccount> accounts, AccountFilterCriteria criteria) {
        return accounts.stream()
                .filter(a -> matches(a.bankName(), criteria.bankName()))
                .filter(a -> matches(a.accountNumber(), criteria.accountNumber()))
                .filter(a -> matches(a.accountType().name(), criteria.accountType()))
                .toList();
    }

    private boolean matches(String value, String filter) {
        return filter == null || filter.isBlank() ||
                value.toLowerCase().contains(filter.toLowerCase());
    }

    @Override
    public List<BankAccount> getAllAccountsForImport(AccountSortCriteria sort, String importId) {
        return sortAccounts(accountsOfImport(importId), sort);
    }

    @Override
    public List<BankAccount> filterAccountsForImport(AccountFilterCriteria criteria, String importId) {
        return applyFilter(accountsOfImport(importId), criteria);
    }

    @Override
    public List<ImportRecord> getAccountImports() {
        if (repository instanceof SnapshotAwareAccountRepository snapshotRepo) {
            return snapshotRepo.findAllImports();
        }
        return List.of();
    }

    private List<BankAccount> accountsOfImport(String importId) {
        if (repository instanceof SnapshotAwareAccountRepository snapshotRepo && importId != null) {
            return snapshotRepo.findByImportId(importId);
        }
        return repository.findAll();
    }
}
