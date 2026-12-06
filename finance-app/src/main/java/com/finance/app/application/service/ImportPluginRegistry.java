package com.finance.app.application.service;

import com.finance.app.domain.model.importing.ImportDataType;
import com.finance.app.domain.port.out.ImportFormatPlugin;

import java.util.List;
import java.util.Optional;

public class ImportPluginRegistry {
    private final List<ImportFormatPlugin<?>> plugins;

    public ImportPluginRegistry(List<ImportFormatPlugin<?>> plugins) {
        this.plugins = List.copyOf(plugins);
    }

    public Optional<ImportFormatPlugin<?>> detect(ImportDataType type, String content) {
        return plugins.stream()
                .filter(p -> p.dataType() == type && p.detects(content))
                .findFirst();
    }

    public List<String> formatNames(ImportDataType type) {
        return plugins.stream().filter(p -> p.dataType() == type).map(ImportFormatPlugin::formatName).toList();
    }
}
