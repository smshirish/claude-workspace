package com.finance.app.infrastructure.adapter.out.persistence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;

import static org.assertj.core.api.Assertions.assertThat;

class JsonFileAccountIdResolverReloadTest {

    @TempDir Path dir;

    // T.JAR1
    @Test
    void resolve_fileRewritten_reloadsWithoutNewInstance() throws Exception {
        Path f = dir.resolve("m.json");
        Files.writeString(f, "{\"ANON-0001\":\"X\"}");
        var sut = new JsonFileAccountIdResolver(f.toString());
        assertThat(sut.resolve("ANON-0001")).isEqualTo("X");
        assertThat(sut.resolve("ANON-0002")).isEqualTo("ANON-0002");

        Files.writeString(f, "{\"ANON-0001\":\"X\",\"ANON-0002\":\"Y\"}");
        Files.setLastModifiedTime(f, FileTime.fromMillis(System.currentTimeMillis() + 5000));

        assertThat(sut.resolve("ANON-0002")).isEqualTo("Y");
    }

    // T.JAR2
    @Test
    void resolve_fileCreatedAfterConstruction_pickedUp() throws Exception {
        Path f = dir.resolve("late.json");
        var sut = new JsonFileAccountIdResolver(f.toString());
        assertThat(sut.resolve("ANON-0001")).isEqualTo("ANON-0001");

        Files.writeString(f, "{\"ANON-0001\":\"X\"}");

        assertThat(sut.resolve("ANON-0001")).isEqualTo("X");
    }
}
