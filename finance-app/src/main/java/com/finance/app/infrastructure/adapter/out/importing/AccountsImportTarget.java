package com.finance.app.infrastructure.adapter.out.importing;

import com.finance.app.domain.exception.AccountImportException;
import com.finance.app.domain.model.BankAccount;
import com.finance.app.domain.model.importing.AccountImport;
import com.finance.app.domain.model.importing.ImportDataType;
import com.finance.app.domain.port.out.AnonymisationMappingRepository;
import com.finance.app.domain.port.out.ImportTarget;
import com.finance.app.domain.port.out.SnapshotAwareAccountRepository;
import com.finance.app.domain.service.AccountNumberAnonymiser;

import java.time.Clock;
import java.util.List;
import java.util.Map;

public class AccountsImportTarget implements ImportTarget<AccountImport> {

    private final SnapshotAwareAccountRepository snapshotRepo;
    private final AnonymisationMappingRepository mappingRepo;
    private final AccountNumberAnonymiser anonymiser = new AccountNumberAnonymiser();

    public AccountsImportTarget(SnapshotAwareAccountRepository snapshotRepo,
                                AnonymisationMappingRepository mappingRepo) {
        this.snapshotRepo = snapshotRepo;
        this.mappingRepo = mappingRepo;
    }

    public AccountsImportTarget(SnapshotAwareAccountRepository snapshotRepo,
                                AnonymisationMappingRepository mappingRepo,
                                Clock clock) {
        this.snapshotRepo = snapshotRepo;
        this.mappingRepo = mappingRepo;
    }

    @Override public ImportDataType dataType() { return ImportDataType.ACCOUNTS; }

    @Override
    public void save(AccountImport p) {
        if (!p.anonymise()) {
            snapshotRepo.saveSnapshot(p.accounts(), p.asOfDate());
            return;
        }
        Map<String, String> before = mappingRepo.load();
        AccountNumberAnonymiser.Result r = anonymiser.assign(before,
                p.accounts().stream().map(BankAccount::accountNumber).toList());
        List<BankAccount> anonAccounts = p.accounts().stream()
                .map(a -> a.withResolvedAccountNumber(r.realToAnon().get(a.accountNumber())))
                .toList();
        if (r.changed()) mappingRepo.save(r.anonToReal());
        try {
            snapshotRepo.saveSnapshot(anonAccounts, p.asOfDate());
        } catch (RuntimeException e) {
            if (r.changed()) mappingRepo.save(before);
            throw new AccountImportException("Could not save account snapshot: " + e.getMessage(), e);
        }
    }
}
