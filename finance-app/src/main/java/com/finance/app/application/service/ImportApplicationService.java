package com.finance.app.application.service;

import com.finance.app.domain.exception.UnrecognisedFormatException;
import com.finance.app.domain.model.importing.ImportDataType;
import com.finance.app.domain.model.importing.ImportPreview;
import com.finance.app.domain.model.importing.ParseResult;
import com.finance.app.domain.model.importing.PendingImport;
import com.finance.app.domain.port.in.ConfirmImportUseCase;
import com.finance.app.domain.port.in.PreviewImportUseCase;
import com.finance.app.domain.port.out.ImportFormatPlugin;
import com.finance.app.domain.port.out.ImportTarget;

import java.util.List;

public class ImportApplicationService implements PreviewImportUseCase, ConfirmImportUseCase {
    private final ImportPluginRegistry registry;
    private final List<ImportTarget<?>> targets;

    public ImportApplicationService(ImportPluginRegistry registry, List<ImportTarget<?>> targets) {
        this.registry = registry;
        this.targets = List.copyOf(targets);
    }

    @Override
    public PendingImport preview(ImportDataType type, String content) {
        ImportFormatPlugin<?> plugin = registry.detect(type, content)
                .orElseThrow(() -> new UnrecognisedFormatException(registry.formatNames(type)));
        ParseResult parsed = plugin.parse(content);
        var preview = new ImportPreview(type, plugin.formatName(), parsed.asOfDate(),
                type.columns(), parsed.rows(), parsed.errors(), parsed.dateRange());
        Object payload = parsed.hasErrors() ? null : plugin.map(parsed);
        return new PendingImport(preview, payload);
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void confirm(PendingImport pending) {
        if (pending.preview().hasErrors() || pending.domainPayload() == null) {
            throw new IllegalStateException("Import has errors and cannot be confirmed");
        }
        ImportDataType type = pending.preview().dataType();
        ImportTarget target = targets.stream().filter(t -> t.dataType() == type).findFirst()
                .orElseThrow(() -> new IllegalStateException("No import target for " + type));
        target.save(pending.domainPayload());
    }
}
