package com.finance.app.application.service;

import com.finance.app.domain.model.importing.ImportDataType;
import com.finance.app.domain.model.importing.PendingImport;
import com.finance.app.domain.port.in.ConfirmImportUseCase;
import com.finance.app.domain.port.in.PreviewImportUseCase;
import com.finance.app.domain.port.out.ImportTarget;

import java.util.List;

public class ImportApplicationService implements PreviewImportUseCase, ConfirmImportUseCase {
    public ImportApplicationService(ImportPluginRegistry registry, List<ImportTarget<?>> targets) {}

    @Override
    public PendingImport preview(ImportDataType type, String content) {
        throw new UnsupportedOperationException("not implemented");
    }

    @Override
    public void confirm(PendingImport pending) {
        throw new UnsupportedOperationException("not implemented");
    }
}
