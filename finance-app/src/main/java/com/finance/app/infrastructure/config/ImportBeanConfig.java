package com.finance.app.infrastructure.config;

import com.finance.app.application.service.ImportApplicationService;
import com.finance.app.application.service.ImportPluginRegistry;
import com.finance.app.domain.port.out.AnonymisationMappingRepository;
import com.finance.app.domain.port.out.SnapshotAwareAccountRepository;
import com.finance.app.infrastructure.adapter.out.importing.AccountsImportTarget;
import com.finance.app.infrastructure.adapter.out.importing.BankAccountsSheetPlugin;
import com.finance.app.infrastructure.adapter.out.importing.FinanceAppAccountsCsvPlugin;
import com.finance.app.infrastructure.adapter.out.persistence.JsonFileAnonymisationMappingRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import java.time.Clock;
import com.finance.app.domain.port.out.FxPairConfigRepository;
import com.finance.app.domain.port.out.IbkrFxRateRepository;
import com.finance.app.domain.port.out.IbkrSnapshotRepository;
import com.finance.app.domain.port.out.TradeRepository;
import com.finance.app.infrastructure.adapter.out.importing.IbkrActivityStatementPlugin;
import com.finance.app.infrastructure.adapter.out.importing.IbkrFlexTradesPlugin;
import com.finance.app.infrastructure.adapter.out.importing.ImportDateFormats;
import com.finance.app.infrastructure.adapter.out.importing.TradesImportTarget;
import com.finance.app.infrastructure.adapter.out.importing.IbkrFlexQueryPlugin;
import com.finance.app.infrastructure.adapter.out.importing.PortfolioImportTarget;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class ImportBeanConfig {

    @Bean
    public ImportDateFormats importDateFormats(
            @Value("${finance.import.ibkr-flex.date-formats}") List<String> dateFormats,
            @Value("${finance.import.ibkr-flex.date-time-formats}") List<String> dateTimeFormats) {
        return new ImportDateFormats(dateFormats, dateTimeFormats);
    }

    /** Single registration point for import format plugins. */
    @Bean
    public ImportPluginRegistry importPluginRegistry(Clock clock, FxPairConfigRepository fxPairConfigRepository,
                                                     ImportDateFormats dateFormats) {
        return new ImportPluginRegistry(List.of(new IbkrFlexQueryPlugin(dateFormats, fxPairConfigRepository),
                new IbkrActivityStatementPlugin(),
                new IbkrFlexTradesPlugin(dateFormats), new BankAccountsSheetPlugin(clock),
                new FinanceAppAccountsCsvPlugin(clock)));
    }

    @Bean
    public AnonymisationMappingRepository anonymisationMappingRepository(
            @Value("${finance.anonymisation.mapping-file:}") String path) {
        return new JsonFileAnonymisationMappingRepository(path);
    }

    @Bean
    public AccountsImportTarget accountsImportTarget(@Lazy SnapshotAwareAccountRepository repository,
                                                     AnonymisationMappingRepository mappingRepository,
                                                     Clock clock) {
        return new AccountsImportTarget(repository, mappingRepository, clock);
    }

    @Bean
    public PortfolioImportTarget portfolioImportTarget(IbkrSnapshotRepository repository,
                                                       TradeRepository tradeRepository,
                                                       IbkrFxRateRepository fxRateRepository,
                                                       Clock clock) {
        return new PortfolioImportTarget(repository, tradeRepository, fxRateRepository, clock);
    }

    @Bean
    public TradesImportTarget tradesImportTarget(TradeRepository tradeRepository, Clock clock) {
        return new TradesImportTarget(tradeRepository, clock);
    }

    // One instance implements both PreviewImportUseCase and ConfirmImportUseCase.
    @Bean
    public ImportApplicationService importApplicationService(ImportPluginRegistry registry,
                                                             PortfolioImportTarget portfolioTarget,
                                                             TradesImportTarget tradesTarget,
                                                             AccountsImportTarget accountsTarget) {
        return new ImportApplicationService(registry, List.of(portfolioTarget, tradesTarget, accountsTarget));
    }
}
