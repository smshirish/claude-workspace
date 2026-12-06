package com.finance.app.infrastructure.adapter.out.importing;

import com.finance.app.domain.model.importing.AccountImport;
import com.finance.app.domain.model.importing.ImportDataType;
import com.finance.app.domain.port.out.AnonymisationMappingRepository;
import com.finance.app.domain.port.out.ImportTarget;
import com.finance.app.domain.port.out.SnapshotAwareAccountRepository;

public class AccountsImportTarget implements ImportTarget<AccountImport> {

    public AccountsImportTarget(SnapshotAwareAccountRepository snapshotRepo,
                                AnonymisationMappingRepository mappingRepo) {
        throw new UnsupportedOperationException("not implemented");
    }

    @Override public ImportDataType dataType() { throw new UnsupportedOperationException("not implemented"); }
    @Override public void save(AccountImport payload) { throw new UnsupportedOperationException("not implemented"); }
}
