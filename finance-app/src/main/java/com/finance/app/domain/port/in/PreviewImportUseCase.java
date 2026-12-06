package com.finance.app.domain.port.in;

import com.finance.app.domain.model.importing.ImportDataType;
import com.finance.app.domain.model.importing.PendingImport;

public interface PreviewImportUseCase {
    PendingImport preview(ImportDataType type, String content);
}
