package com.finance.app.infrastructure.adapter.out.persistence;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finance.app.domain.port.out.AccountIdResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.util.Collections;
import java.util.Map;

/** Resolves ANON ids; reloads the mapping file whenever its lastModified or size changes. */
public class JsonFileAccountIdResolver implements AccountIdResolver {

    private static final Logger log = LoggerFactory.getLogger(JsonFileAccountIdResolver.class);

    private final String path;
    private Map<String, String> anonToReal = Collections.emptyMap();
    private boolean initialised;
    private boolean exists;
    private long lastModified;
    private long size;

    public JsonFileAccountIdResolver(String mappingFilePath) {
        this.path = mappingFilePath;
        refresh();
    }

    @Override
    public synchronized String resolve(String id) {
        refresh();
        return anonToReal.getOrDefault(id, id);
    }

    private void refresh() {
        if (path == null || path.isBlank()) return;
        File file = new File(path);
        boolean nowExists = file.exists();
        long mod = nowExists ? file.lastModified() : 0;
        long len = nowExists ? file.length() : 0;
        if (initialised && nowExists == exists && mod == lastModified && len == size) return;
        initialised = true;
        exists = nowExists;
        lastModified = mod;
        size = len;
        anonToReal = loadMapping(file);
    }

    private static Map<String, String> loadMapping(File file) {
        if (!file.exists()) {
            log.info("Anonymisation mapping file not found at {} — account numbers displayed as-is", file);
            return Collections.emptyMap();
        }
        try {
            Map<String, String> mapping = new ObjectMapper().readValue(
                    file, new TypeReference<Map<String, String>>() {});
            log.info("Loaded anonymisation mapping: {} entries from {}", mapping.size(), file);
            return Collections.unmodifiableMap(mapping);
        } catch (Exception e) {
            log.warn("Failed to load anonymisation mapping from {} — account numbers displayed as-is: {}",
                    file, e.getMessage());
            return Collections.emptyMap();
        }
    }
}
