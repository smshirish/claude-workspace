package com.finance.app.infrastructure.adapter.out.persistence;

import com.finance.app.domain.model.FxRates;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.*;

class JsonFxRateConfigRepositoryTest {

    @TempDir
    Path tempDir;

    // T.FXREPO1
    @Test
    void load_filePresent_returnsConfiguredRates() throws IOException {
        Path fxFile = tempDir.resolve("fx-rates.json");
        Files.writeString(fxFile, "{\"USD\": 0.90, \"EUR\": 1.05}");
        var sut = new JsonFxRateConfigRepository(fxFile);

        FxRates rates = sut.load();

        assertThat(rates.rate("USD").value()).isEqualByComparingTo("0.90");
        assertThat(rates.rate("USD").isFallback()).isFalse();
        assertThat(rates.rate("EUR").value()).isEqualByComparingTo("1.05");
        assertThat(rates.rate("EUR").isFallback()).isFalse();
    }

    // T.FXREPO2
    @Test
    void load_fileAbsent_returnsEmptyFxRatesWithFallbackForAllCurrencies() {
        Path absentFile = tempDir.resolve("nonexistent.json");
        var sut = new JsonFxRateConfigRepository(absentFile);

        FxRates rates = sut.load();

        assertThat(rates.rate("USD").isFallback()).isTrue();
        assertThat(rates.rate("USD").value()).isEqualByComparingTo(BigDecimal.ONE);
    }
}
