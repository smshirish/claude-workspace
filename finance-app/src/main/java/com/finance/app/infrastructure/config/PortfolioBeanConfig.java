package com.finance.app.infrastructure.config;

import com.finance.app.application.service.PortfolioApplicationService;
import com.finance.app.domain.port.in.GetPortfolioUseCase;
import com.finance.app.domain.port.in.ImportIbkrSnapshotUseCase;
import com.finance.app.domain.port.out.FxRateConfigRepository;
import com.finance.app.domain.port.out.IbkrFlexQueryParser;
import com.finance.app.domain.port.out.IbkrSnapshotRepository;
import com.finance.app.domain.port.out.SnapshotAwareAccountRepository;
import com.finance.app.infrastructure.adapter.out.persistence.CsvFileIbkrSnapshotRepository;
import com.finance.app.infrastructure.adapter.out.persistence.JsonFxRateConfigRepository;
import com.finance.app.infrastructure.adapter.out.persistence.OpenCsvIbkrFlexQueryParser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;

import java.nio.file.Path;

@Configuration
public class PortfolioBeanConfig {

    @Bean
    public IbkrSnapshotRepository ibkrSnapshotRepository(
            @Value("${finance.storage.ibkr-data-dir}") String ibkrDataDir) {
        return new CsvFileIbkrSnapshotRepository(Path.of(ibkrDataDir));
    }

    @Bean
    public FxRateConfigRepository fxRateConfigRepository(
            @Value("${finance.storage.fx-rates-file}") String fxRatesFile) {
        return new JsonFxRateConfigRepository(Path.of(fxRatesFile));
    }

    @Bean
    public IbkrFlexQueryParser ibkrFlexQueryParser() {
        return new OpenCsvIbkrFlexQueryParser();
    }

    @Bean
    public GetPortfolioUseCase getPortfolioUseCase(
            @Lazy SnapshotAwareAccountRepository accountRepository,
            IbkrSnapshotRepository ibkrSnapshotRepository,
            FxRateConfigRepository fxRateConfigRepository,
            IbkrFlexQueryParser ibkrFlexQueryParser) {
        return new PortfolioApplicationService(accountRepository, ibkrSnapshotRepository,
                fxRateConfigRepository, ibkrFlexQueryParser);
    }

    @Bean
    public ImportIbkrSnapshotUseCase importIbkrSnapshotUseCase(
            @Lazy SnapshotAwareAccountRepository accountRepository,
            IbkrSnapshotRepository ibkrSnapshotRepository,
            FxRateConfigRepository fxRateConfigRepository,
            IbkrFlexQueryParser ibkrFlexQueryParser) {
        return new PortfolioApplicationService(accountRepository, ibkrSnapshotRepository,
                fxRateConfigRepository, ibkrFlexQueryParser);
    }
}
