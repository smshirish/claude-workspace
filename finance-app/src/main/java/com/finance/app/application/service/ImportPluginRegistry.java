package com.finance.app.application.service;

import com.finance.app.domain.model.importing.ImportDataType;
import com.finance.app.domain.port.out.ImportFormatPlugin;

import java.util.List;
import java.util.Optional;

public class ImportPluginRegistry {
    public ImportPluginRegistry(List<ImportFormatPlugin<?>> plugins) {}

    public Optional<ImportFormatPlugin<?>> detect(ImportDataType type, String content) {
        throw new UnsupportedOperationException("not implemented");
    }

    public List<String> formatNames(ImportDataType type) {
        throw new UnsupportedOperationException("not implemented");
    }
}
