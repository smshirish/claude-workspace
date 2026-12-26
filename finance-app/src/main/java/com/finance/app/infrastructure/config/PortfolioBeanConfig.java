package com.finance.app.infrastructure.config;

import com.finance.app.application.service.PortfolioApplicationService;
import com.finance.app.domain.port.in.GetPortfolioUseCase;
import com.finance.app.domain.port.out.FxPairConfigRepository;
import com.finance.app.domain.port.out.FxRateConfigRepository;
import com.finance.app.domain.port.out.IbkrFxRateRepository;
import com.finance.app.domain.port.out.HoldingsRepository;
import com.finance.app.domain.port.out.SnapshotAwareAccountRepository;
import com.finance.app.domain.port.out.TradeRepository;
import com.finance.app.infrastructure.adapter.out.persistence.CsvFileIbkrFxRateRepository;
import com.finance.app.infrastructure.adapter.out.persistence.CsvFileHoldingsRepository;
import com.finance.app.infrastructure.adapter.out.persistence.CsvFileTradeRepository;
import com.finance.app.infrastructure.adapter.out.persistence.JsonFxRateConfigRepository;
import com.finance.app.infrastructure.adapter.out.persistence.YamlFxPairConfigRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;

import java.nio.file.Path;

@Configuration
public class PortfolioBeanConfig {

    @Bean
    public HoldingsRepository holdingsRepository(
            @Value("${finance.storage.ibkr-data-dir}") String ibkrDataDir) {
        return new CsvFileHoldingsRepository(Path.of(ibkrDataDir));
    }

    @Bean
    public TradeRepository tradeRepository(
            @Value("${finance.storage.ibkr-data-dir}") String ibkrDataDir) {
        return new CsvFileTradeRepository(Path.of(ibkrDataDir).resolve("trades.csv"));
    }

    @Bean
    public FxRateConfigRepository fxRateConfigRepository(
            @Value("${finance.storage.fx-rates-file}") String fxRatesFile) {
        return new JsonFxRateConfigRepository(Path.of(fxRatesFile));
    }

    @Bean
    public FxPairConfigRepository fxPairConfigRepository(
            @Value("${finance.storage.fx-pairs-file}") String fxPairsFile) {
        return new YamlFxPairConfigRepository(Path.of(fxPairsFile));
    }

    @Bean
    public IbkrFxRateRepository ibkrFxRateRepository(
            @Value("${finance.storage.ibkr-data-dir}") String ibkrDataDir) {
        return new CsvFileIbkrFxRateRepository(Path.of(ibkrDataDir).resolve("ibkr-fx-rates.csv"));
    }

    @Bean
    public GetPortfolioUseCase getPortfolioUseCase(
            @Lazy SnapshotAwareAccountRepository accountRepository,
            HoldingsRepository holdingsRepository,
            FxRateConfigRepository fxRateConfigRepository,
            TradeRepository tradeRepository,
            IbkrFxRateRepository ibkrFxRateRepository) {
        return new PortfolioApplicationService(accountRepository, holdingsRepository,
                fxRateConfigRepository, tradeRepository, ibkrFxRateRepository);
    }
}
