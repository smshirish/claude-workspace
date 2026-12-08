package com.finance.app.infrastructure.adapter.out.persistence;

import com.finance.app.domain.model.IbkrFxRate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CsvFileIbkrFxRateRepositoryTest {

    @TempDir
    Path dir;

    private static IbkrFxRate rate(String from, String value) {
        return new IbkrFxRate(from, "CHF", LocalDate.of(2026, 12, 4), new BigDecimal(value));
    }

    // T.FXCSV1
    @Test
    void replaceAll_thenFindAllOnNewInstance_returnsSameRates() {
        Path file = dir.resolve("ibkr-fx-rates.csv");
        var usd = rate("USD", "0.85257");
        var eur = rate("EUR", "0.92312");

        new CsvFileIbkrFxRateRepository(file).replaceAll(List.of(usd, eur));

        assertThat(new CsvFileIbkrFxRateRepository(file).findAll()).containsExactlyInAnyOrder(usd, eur);
    }

    // T.FXCSV2
    @Test
    void findAll_missingFile_empty() {
        assertThat(new CsvFileIbkrFxRateRepository(dir.resolve("none.csv")).findAll()).isEmpty();
    }

    // T.FXCSV3
    @Test
    void replaceAll_secondCall_overwrites() {
        var repo = new CsvFileIbkrFxRateRepository(dir.resolve("ibkr-fx-rates.csv"));
        repo.replaceAll(List.of(rate("USD", "0.81"), rate("EUR", "0.91")));

        repo.replaceAll(List.of(rate("USD", "0.85")));

        assertThat(repo.findAll()).containsExactly(rate("USD", "0.85"));
    }

    // T.FXCSV4
    @Test
    void findAll_rowWithMissingColumn_skippedAndValidRowsReturned() throws IOException {
        Path file = dir.resolve("ibkr-fx-rates.csv");
        var repo = new CsvFileIbkrFxRateRepository(file);
        repo.replaceAll(List.of(rate("USD", "0.85")));
        // two columns only: the rate is missing
        Files.writeString(file, "\"EUR/CHF\",\"2026-12-04\"\n", StandardOpenOption.APPEND);

        assertThat(repo.findAll()).containsExactly(rate("USD", "0.85"));
    }
}
