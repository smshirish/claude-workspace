package com.finance.app.domain.port.in;

import com.finance.app.domain.model.importing.PendingImport;

public interface ConfirmImportUseCase {
    void confirm(PendingImport pending);
}
