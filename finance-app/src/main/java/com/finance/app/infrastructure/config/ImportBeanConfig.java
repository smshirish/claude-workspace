package com.finance.app.infrastructure.config;

import com.finance.app.application.service.ImportApplicationService;
import com.finance.app.application.service.ImportPluginRegistry;
import com.finance.app.domain.port.in.ConfirmImportUseCase;
import com.finance.app.domain.port.in.PreviewImportUseCase;
import com.finance.app.domain.port.out.IbkrSnapshotRepository;
import com.finance.app.infrastructure.adapter.out.importing.IbkrActivityStatementPlugin;
import com.finance.app.infrastructure.adapter.out.importing.IbkrFlexQueryPlugin;
import com.finance.app.infrastructure.adapter.out.importing.PortfolioImportTarget;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class ImportBeanConfig {

    /** Single registration point for import format plugins. */
    @Bean
    public ImportPluginRegistry importPluginRegistry() {
        return new ImportPluginRegistry(List.of(new IbkrFlexQueryPlugin(), new IbkrActivityStatementPlugin()));
    }

    @Bean
    public PortfolioImportTarget portfolioImportTarget(IbkrSnapshotRepository repository) {
        return new PortfolioImportTarget(repository);
    }

    // Each port is exposed as a method-reference bean so injection by type is unambiguous
    // (the service itself implements both ports).
    @Bean
    public PreviewImportUseCase previewImportUseCase(ImportPluginRegistry registry,
                                                     PortfolioImportTarget portfolioTarget) {
        return new ImportApplicationService(registry, List.of(portfolioTarget))::preview;
    }

    @Bean
    public ConfirmImportUseCase confirmImportUseCase(ImportPluginRegistry registry,
                                                     PortfolioImportTarget portfolioTarget) {
        return new ImportApplicationService(registry, List.of(portfolioTarget))::confirm;
    }
}
