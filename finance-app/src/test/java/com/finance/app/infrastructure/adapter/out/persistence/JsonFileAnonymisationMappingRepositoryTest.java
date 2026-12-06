package com.finance.app.infrastructure.adapter.out.persistence;

import com.finance.app.domain.exception.AccountImportException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JsonFileAnonymisationMappingRepositoryTest {

    @TempDir Path dir;

    // T.JMR1
    @Test
    void load_missingFile_emptyMap() {
        assertThat(new JsonFileAnonymisationMappingRepository(dir.resolve("m.json").toString()).load()).isEmpty();
    }

    // T.JMR2
    @Test
    void load_blankPath_notConfigured() {
        var sut = new JsonFileAnonymisationMappingRepository("");
        assertThatThrownBy(sut::load).isInstanceOf(AccountImportException.class)
                .hasMessageContaining("not configured");
    }

    // T.JMR3
    @Test
    void load_malformedArrayOrNonStringValues_throws() throws Exception {
        for (String content : new String[]{"{not json", "[\"a\"]", "{\"ANON-0001\": 5}"}) {
            Path f = dir.resolve("bad.json");
            Files.writeString(f, content);
            var sut = new JsonFileAnonymisationMappingRepository(f.toString());
            assertThatThrownBy(sut::load).isInstanceOf(AccountImportException.class)
                    .hasMessageContaining("Cannot read anonymisation mapping file");
        }
    }

    // T.JMR4
    @Test
    void save_createsParentsRoundTripsSortedNoTmpLeft() throws Exception {
        Path f = dir.resolve("sub/deeper/m.json");
        var sut = new JsonFileAnonymisationMappingRepository(f.toString());

        sut.save(Map.of("ANON-0002", "B", "ANON-0001", "A"));

        assertThat(sut.load()).isEqualTo(Map.of("ANON-0001", "A", "ANON-0002", "B"));
        String text = Files.readString(f);
        assertThat(text.indexOf("ANON-0001")).isLessThan(text.indexOf("ANON-0002"));
        try (Stream<Path> files = Files.list(f.getParent())) {
            assertThat(files.map(p -> p.getFileName().toString())).containsExactly("m.json");
        }
    }
}
