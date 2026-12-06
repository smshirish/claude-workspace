package com.finance.app.infrastructure.config;

import com.finance.app.application.service.AccountApplicationService;
import com.finance.app.domain.port.in.GetSnapshotDatesUseCase;
import com.finance.app.domain.port.in.SnapshotAwareFilterAccountsUseCase;
import com.finance.app.domain.port.in.SnapshotAwareGetAllAccountsUseCase;
import com.finance.app.domain.port.in.ImportAccountsUseCase;
import com.finance.app.domain.port.out.AccountFileParser;
import com.finance.app.domain.port.out.AccountIdResolver;
import com.finance.app.domain.port.out.SnapshotAwareAccountRepository;
import com.finance.app.infrastructure.adapter.out.persistence.JsonFileAccountIdResolver;
import com.finance.app.infrastructure.adapter.out.persistence.OpenCsvAccountParser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;

import java.time.Clock;

@Configuration
public class AccountBeanConfig {

    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }

    @Bean
    public AccountIdResolver accountIdResolver(
            @Value("${finance.anonymisation.mapping-file:}") String mappingFilePath) {
        return new JsonFileAccountIdResolver(mappingFilePath);
    }

    @Bean
    public AccountFileParser accountFileParser(Clock clock) {
        return new OpenCsvAccountParser(clock);
    }

    // Each port gets its own @Bean method (rather than one shared AccountApplicationService bean)
    // so @MockBean on one port in older tests doesn't remove the others from the context.
    @Bean
    public ImportAccountsUseCase importAccountsUseCase(AccountFileParser parser,
                                                        @Lazy SnapshotAwareAccountRepository repository) {
        return new AccountApplicationService(parser, repository);
    }

    @Bean
    public SnapshotAwareGetAllAccountsUseCase getAllAccountsUseCase(AccountFileParser parser,
                                                        @Lazy SnapshotAwareAccountRepository repository) {
        return new AccountApplicationService(parser, repository);
    }

    @Bean
    public SnapshotAwareFilterAccountsUseCase filterAccountsUseCase(AccountFileParser parser,
                                                        @Lazy SnapshotAwareAccountRepository repository) {
        return new AccountApplicationService(parser, repository);
    }

    @Bean
    public GetSnapshotDatesUseCase getSnapshotDatesUseCase(AccountFileParser parser,
                                                            @Lazy SnapshotAwareAccountRepository repository) {
        return new AccountApplicationService(parser, repository);
    }
}
