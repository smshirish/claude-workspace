package com.finance.app.infrastructure.adapter.out.persistence;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.finance.app.domain.exception.AccountImportException;
import com.finance.app.domain.port.out.AnonymisationMappingRepository;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.TreeMap;

public class JsonFileAnonymisationMappingRepository implements AnonymisationMappingRepository {

    private static final String NOT_CONFIGURED =
            "Anonymisation mapping file path is not configured (finance.anonymisation.mapping-file)";

    private final String path;
    private final ObjectMapper mapper = new ObjectMapper()
            .enable(SerializationFeature.INDENT_OUTPUT)
            .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS);

    public JsonFileAnonymisationMappingRepository(String path) {
        this.path = path;
    }

    @Override
    public Map<String, String> load() {
        if (path == null || path.isBlank()) throw new AccountImportException(NOT_CONFIGURED);
        Path file = Path.of(path);
        if (!Files.exists(file)) return new TreeMap<>();
        try {
            Map<String, Object> raw = mapper.readValue(file.toFile(), new TypeReference<Map<String, Object>>() {});
            if (raw == null) throw new IllegalArgumentException("not a JSON object");
            Map<String, String> m = new java.util.LinkedHashMap<>();
            for (Map.Entry<String, Object> e : raw.entrySet()) {
                if (!(e.getValue() instanceof String s)) {
                    throw new IllegalArgumentException("value for '" + e.getKey() + "' is not a string");
                }
                m.put(e.getKey(), s);
            }
            return m;
        } catch (Exception e) {
            throw new AccountImportException("Cannot read anonymisation mapping file " + path + ": " + e.getMessage(), e);
        }
    }

    @Override
    public void save(Map<String, String> anonToReal) {
        if (path == null || path.isBlank()) throw new AccountImportException(NOT_CONFIGURED);
        Path file = Path.of(path).toAbsolutePath();
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            Files.createDirectories(file.getParent());
            mapper.writeValue(tmp.toFile(), new TreeMap<>(anonToReal));
            Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException | RuntimeException e) {
            try { Files.deleteIfExists(tmp); } catch (IOException ignored) { }
            throw new AccountImportException("Cannot write anonymisation mapping file " + path + ": " + e.getMessage(), e);
        }
    }
}
