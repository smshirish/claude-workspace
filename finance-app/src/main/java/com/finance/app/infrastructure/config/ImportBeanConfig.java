package com.finance.app.infrastructure.config;

import com.finance.app.application.service.ImportApplicationService;
import com.finance.app.application.service.ImportPluginRegistry;
import com.finance.app.domain.port.out.IbkrSnapshotRepository;
import com.finance.app.domain.port.out.TradeRepository;
import com.finance.app.infrastructure.adapter.out.importing.IbkrActivityStatementPlugin;
import com.finance.app.infrastructure.adapter.out.importing.IbkrFlexTradesPlugin;
import com.finance.app.infrastructure.adapter.out.importing.TradesImportTarget;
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
        return new ImportPluginRegistry(List.of(new IbkrFlexQueryPlugin(), new IbkrActivityStatementPlugin(),
                new IbkrFlexTradesPlugin()));
    }

    @Bean
    public PortfolioImportTarget portfolioImportTarget(IbkrSnapshotRepository repository,
                                                       TradeRepository tradeRepository) {
        return new PortfolioImportTarget(repository, tradeRepository);
    }

    @Bean
    public TradesImportTarget tradesImportTarget(TradeRepository tradeRepository) {
        return new TradesImportTarget(tradeRepository);
    }

    // One instance implements both PreviewImportUseCase and ConfirmImportUseCase.
    @Bean
    public ImportApplicationService importApplicationService(ImportPluginRegistry registry,
                                                             PortfolioImportTarget portfolioTarget,
                                                             TradesImportTarget tradesTarget) {
        return new ImportApplicationService(registry, List.of(portfolioTarget, tradesTarget));
    }
}
