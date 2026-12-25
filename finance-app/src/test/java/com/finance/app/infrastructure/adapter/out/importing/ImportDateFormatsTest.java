package com.finance.app.infrastructure.adapter.out.importing;

import com.finance.app.domain.port.out.FxPairConfigRepository;
import com.finance.app.infrastructure.config.ImportBeanConfig;
import org.junit.jupiter.api.Test;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class ImportDateFormatsTest {

    private final ApplicationContextRunner context = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withInitializer(c -> c.addBeanFactoryPostProcessor(f ->
                    Arrays.stream(f.getBeanDefinitionNames())
                            .forEach(n -> f.getBeanDefinition(n).setLazyInit(true))))
            // SpringApplication installs this at runtime; it splits comma-separated lists.
            .withInitializer(c -> c.getBeanFactory().setConversionService(
                    ApplicationConversionService.getSharedInstance()))
            .withBean(Clock.class, Clock::systemUTC)
            .withBean(FxPairConfigRepository.class, () -> mock(FxPairConfigRepository.class))
            .withUserConfiguration(ImportBeanConfig.class);

    @Test
    void applicationYml_acceptsBothDateFormats() {
        context.run(c -> {
            ImportDateFormats sut = c.getBean(ImportDateFormats.class);
            assertThat(sut.parseDate("2026-12-24")).isEqualTo(LocalDate.of(2026, 12, 24));
            assertThat(sut.parseDate("24/12/2026")).isEqualTo(LocalDate.of(2026, 12, 24));
            assertThat(sut.parseDateTime("2026-12-24 10:15")).isEqualTo("2026-12-24T10:15");
            assertThat(sut.parseDateTime("24/12/2026 10:15")).isEqualTo("2026-12-24T10:15");
        });
    }

    @Test
    void overriddenProperty_changesAcceptedFormats() {
        context.withPropertyValues("finance.import.ibkr-flex.date-formats=yyyyMMdd").run(c -> {
            ImportDateFormats sut = c.getBean(ImportDateFormats.class);
            assertThat(sut.parseDate("20261224")).isEqualTo(LocalDate.of(2026, 12, 24));
            assertThat(sut.dateHint()).isEqualTo("YYYYMMDD");
            assertThatThrownBy(() -> sut.parseDate("2026-12-24")).isInstanceOf(DateTimeParseException.class);
        });
    }

    @Test
    void impossibleDate_rejected() {
        var sut = new ImportDateFormats(List.of("dd/MM/yyyy"), List.of("dd/MM/yyyy HH:mm"));
        assertThatThrownBy(() -> sut.parseDate("31/02/2026")).isInstanceOf(DateTimeParseException.class);
    }

    @Test
    void emptyOrInvalidPatterns_rejectedAtConstruction() {
        assertThatThrownBy(() -> new ImportDateFormats(List.of(), List.of("dd/MM/yyyy HH:mm")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ImportDateFormats(List.of("foo"), List.of("dd/MM/yyyy HH:mm")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
