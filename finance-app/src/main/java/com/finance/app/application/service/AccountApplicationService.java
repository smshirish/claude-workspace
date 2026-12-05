package com.finance.app.application.service;

import com.finance.app.domain.exception.AccountImportException;
import com.finance.app.domain.model.AccountFilterCriteria;
import com.finance.app.domain.model.AccountSortCriteria;
import com.finance.app.domain.model.BankAccount;
import com.finance.app.domain.model.SortDirection;
import com.finance.app.domain.port.in.FilterAccountsUseCase;
import com.finance.app.domain.port.in.GetAllAccountsUseCase;
import com.finance.app.domain.port.in.GetSnapshotDatesUseCase;
import com.finance.app.domain.port.in.ImportAccountsUseCase;
import com.finance.app.domain.port.in.ImportResult;
import com.finance.app.domain.port.in.SnapshotAwareFilterAccountsUseCase;
import com.finance.app.domain.port.in.SnapshotAwareGetAllAccountsUseCase;
import com.finance.app.domain.port.out.AccountFileParser;
import com.finance.app.domain.port.out.AccountRepository;
import com.finance.app.domain.port.out.SnapshotAwareAccountRepository;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public class AccountApplicationService
        implements ImportAccountsUseCase, GetAllAccountsUseCase, FilterAccountsUseCase,
                   SnapshotAwareGetAllAccountsUseCase, SnapshotAwareFilterAccountsUseCase,
                   GetSnapshotDatesUseCase {

    private final AccountFileParser parser;
    private final AccountRepository repository;

    public AccountApplicationService(AccountFileParser parser, AccountRepository repository) {
        this.parser = Objects.requireNonNull(parser);
        this.repository = Objects.requireNonNull(repository);
    }

    @Override
    public Object importAccounts(ImportAccountsCommand command) {
        var accounts = parser.parse(command.fileContent(), command.fileName());
        if (accounts.isEmpty()) {
            throw new AccountImportException("No accounts found in file: " + command.fileName());
        }
        if (repository instanceof SnapshotAwareAccountRepository snapshotRepo) {
            LocalDate asOfDate = accounts.get(0).asOfDate();
            boolean mixed = accounts.stream().anyMatch(a -> !Objects.equals(a.asOfDate(), asOfDate));
            if (asOfDate == null || mixed) {
                throw new AccountImportException("All rows must share the same asOfDate");
            }
            snapshotRepo.saveSnapshot(accounts, asOfDate);
            return new ImportResult(accounts.size(), asOfDate);
        }
        repository.deleteAll();
        repository.saveAll(accounts);
        return accounts;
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
}
