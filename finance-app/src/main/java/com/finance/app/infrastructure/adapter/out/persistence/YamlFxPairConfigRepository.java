package com.finance.app.infrastructure.adapter.out.persistence;

import com.finance.app.domain.exception.InvalidFxPairConfigException;
import com.finance.app.domain.model.CurrencyPair;
import com.finance.app.domain.port.out.FxPairConfigRepository;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.YAMLException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** Reads the configured currency pairs; the file is re-read on every call. */
public class YamlFxPairConfigRepository implements FxPairConfigRepository {

    private final Path file;

    public YamlFxPairConfigRepository(Path file) {
        this.file = file;
    }

    @Override
    public List<CurrencyPair> load() {
        if (!Files.exists(file)) return List.of();
        Object root;
        try {
            root = new Yaml(new SafeConstructor(new LoaderOptions())).load(Files.readString(file));
        } catch (IOException | YAMLException e) {
            throw new InvalidFxPairConfigException("Cannot read " + file.getFileName() + ": " + e.getMessage());
        }
        if (!(root instanceof Map<?, ?> map) || !map.containsKey("pairs")) return List.of();
        if (!(map.get("pairs") instanceof List<?> entries)) {
            throw new InvalidFxPairConfigException("'pairs' must be a list");
        }
        return entries.stream().map(YamlFxPairConfigRepository::pair).distinct().toList();
    }

    private static CurrencyPair pair(Object entry) {
        try {
            return CurrencyPair.parse(String.valueOf(entry));
        } catch (IllegalArgumentException e) {
            throw new InvalidFxPairConfigException(e.getMessage());
        }
    }
}
