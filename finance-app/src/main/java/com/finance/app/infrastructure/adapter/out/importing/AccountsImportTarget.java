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
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

public class AccountsImportTarget implements ImportTarget<AccountImport> {

    private final SnapshotAwareAccountRepository snapshotRepo;
    private final AnonymisationMappingRepository mappingRepo;
    private final AccountNumberAnonymiser anonymiser = new AccountNumberAnonymiser();

    private final Clock clock;

    public AccountsImportTarget(SnapshotAwareAccountRepository snapshotRepo,
                                AnonymisationMappingRepository mappingRepo) {
        this(snapshotRepo, mappingRepo, Clock.systemDefaultZone());
    }

    public AccountsImportTarget(SnapshotAwareAccountRepository snapshotRepo,
                                AnonymisationMappingRepository mappingRepo,
                                Clock clock) {
        this.snapshotRepo = snapshotRepo;
        this.mappingRepo = mappingRepo;
        this.clock = clock;
    }

    @Override public ImportDataType dataType() { return ImportDataType.ACCOUNTS; }

    private static List<BankAccount> stamp(List<BankAccount> accounts, LocalDateTime now) {
        return accounts.stream().map(a -> a.withImportedAt(now)).toList();
    }

    @Override
    public void save(AccountImport p) {
        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.MILLIS);
        if (!p.anonymise()) {
            snapshotRepo.saveSnapshot(stamp(p.accounts(), now), p.asOfDate(), now);
            return;
        }
        Map<String, String> before = mappingRepo.load();
        AccountNumberAnonymiser.Result r = anonymiser.assign(before,
                p.accounts().stream().map(BankAccount::accountNumber).toList());
        List<BankAccount> anonAccounts = p.accounts().stream()
                .map(a -> a.withResolvedAccountNumber(r.realToAnon().get(a.accountNumber())).withImportedAt(now))
                .toList();
        if (r.changed()) mappingRepo.save(r.anonToReal());
        try {
            snapshotRepo.saveSnapshot(anonAccounts, p.asOfDate(), now);
        } catch (RuntimeException e) {
            if (r.changed()) mappingRepo.save(before);
            throw new AccountImportException("Could not save account snapshot: " + e.getMessage(), e);
        }
    }
}
