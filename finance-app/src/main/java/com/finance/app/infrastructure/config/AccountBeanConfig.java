package com.finance.app.infrastructure.config;

import com.finance.app.application.service.AccountApplicationService;
import com.finance.app.domain.port.in.GetAccountImportsUseCase;
import com.finance.app.domain.port.in.GetSnapshotDatesUseCase;
import com.finance.app.domain.port.in.SnapshotAwareFilterAccountsUseCase;
import com.finance.app.domain.port.in.SnapshotAwareGetAllAccountsUseCase;
import com.finance.app.domain.port.out.AccountIdResolver;
import com.finance.app.domain.port.out.SnapshotAwareAccountRepository;
import com.finance.app.infrastructure.adapter.out.persistence.JsonFileAccountIdResolver;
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

    // Each port gets its own @Bean method (rather than one shared AccountApplicationService bean)
    // so @MockBean on one port in older tests doesn't remove the others from the context.
    @Bean
    public SnapshotAwareGetAllAccountsUseCase getAllAccountsUseCase(
                                                        @Lazy SnapshotAwareAccountRepository repository) {
        return new AccountApplicationService(repository);
    }

    @Bean
    public SnapshotAwareFilterAccountsUseCase filterAccountsUseCase(
                                                        @Lazy SnapshotAwareAccountRepository repository) {
        return new AccountApplicationService(repository);
    }

    // @Primary: the other two beans' runtime type also implements this port.
    @Bean
    @org.springframework.context.annotation.Primary
    public GetAccountImportsUseCase getAccountImportsUseCase(
                                                        @Lazy SnapshotAwareAccountRepository repository) {
        return new AccountApplicationService(repository);
    }

    @Bean
    public GetSnapshotDatesUseCase getSnapshotDatesUseCase(
                                                            @Lazy SnapshotAwareAccountRepository repository) {
        return new AccountApplicationService(repository);
    }
}
