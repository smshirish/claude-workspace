package com.finance.app.infrastructure.adapter.out.importing;

import com.finance.app.domain.model.IbkrSnapshot;
import com.finance.app.domain.model.importing.ImportDataType;
import com.finance.app.domain.port.out.IbkrSnapshotRepository;
import com.finance.app.domain.port.out.ImportTarget;

public class PortfolioImportTarget implements ImportTarget<IbkrSnapshot> {
    private final IbkrSnapshotRepository repository;

    public PortfolioImportTarget(IbkrSnapshotRepository repository) {
        this.repository = repository;
    }

    @Override public ImportDataType dataType() { return ImportDataType.PORTFOLIO; }

    @Override public void save(IbkrSnapshot payload) { repository.save(payload); }
}
