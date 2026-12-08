package com.finance.app.infrastructure.adapter.out.persistence;

import com.finance.app.domain.exception.InvalidFxPairConfigException;
import com.finance.app.domain.model.CurrencyPair;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class YamlFxPairConfigRepositoryTest {

    @TempDir
    Path dir;

    private YamlFxPairConfigRepository repository(String content) throws IOException {
        Path file = dir.resolve("FxRates.yaml");
        Files.writeString(file, content);
        return new YamlFxPairConfigRepository(file);
    }

    // T.YAML1
    @Test
    void load_validFile_pairsInOrderDuplicatesCollapsed() throws Exception {
        var repo = repository("pairs:\n  - USD/CHF\n  - EUR/CHF\n  - USD/CHF\n");

        assertThat(repo.load()).containsExactly(new CurrencyPair("USD", "CHF"), new CurrencyPair("EUR", "CHF"));
    }

    // T.YAML2
    @Test
    void load_missingFile_empty() {
        assertThat(new YamlFxPairConfigRepository(dir.resolve("none.yaml")).load()).isEmpty();
    }

    // T.YAML3
    @ParameterizedTest
    @ValueSource(strings = {"", "other: 1\n"})
    void load_emptyFileOrNoPairsKey_empty(String content) throws Exception {
        assertThat(repository(content).load()).isEmpty();
    }

    // T.YAML4
    @ParameterizedTest
    @ValueSource(strings = {
            "pairs:\n  - USD-CHF\n",
            "pairs:\n  - usd/chf\n",
            "pairs: USD/CHF\n",
            "pairs: [USD/CHF\n"
    })
    void load_malformed_throws(String content) throws Exception {
        var repo = repository(content);

        assertThatThrownBy(() -> repo.load()).isInstanceOf(InvalidFxPairConfigException.class);
    }

    // T.YAML5
    @Test
    void load_fileEditedBetweenCalls_rereads() throws Exception {
        var repo = repository("pairs:\n  - USD/CHF\n");
        repo.load();
        Files.writeString(dir.resolve("FxRates.yaml"), "pairs:\n  - EUR/CHF\n");

        assertThat(repo.load()).containsExactly(new CurrencyPair("EUR", "CHF"));
    }
}
