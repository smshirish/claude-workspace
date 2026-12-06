package com.finance.app.domain.port.in;

import java.io.InputStream;

public interface ImportIbkrSnapshotUseCase {

    record ImportIbkrCommand(InputStream inputStream, String filename) {}

    ImportResult importSnapshot(ImportIbkrCommand command);
}
