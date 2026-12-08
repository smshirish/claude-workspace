package com.finance.app.infrastructure.adapter.out.persistence;

import com.finance.app.domain.model.CurrencyPair;
import com.finance.app.domain.port.out.FxPairConfigRepository;

import java.nio.file.Path;
import java.util.List;

public class YamlFxPairConfigRepository implements FxPairConfigRepository {

    private final Path file;

    public YamlFxPairConfigRepository(Path file) {
        this.file = file;
    }

    @Override
    public List<CurrencyPair> load() {
        throw new UnsupportedOperationException("not implemented");
    }
}
