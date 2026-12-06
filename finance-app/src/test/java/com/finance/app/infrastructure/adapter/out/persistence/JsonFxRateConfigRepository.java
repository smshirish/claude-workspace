package com.finance.app.infrastructure.adapter.out.persistence;

import com.finance.app.domain.model.FxRates;
import com.finance.app.domain.port.out.FxRateConfigRepository;

import java.nio.file.Path;

// Stub — replace with production class when src/main/java/…/JsonFxRateConfigRepository.java is written.
public class JsonFxRateConfigRepository implements FxRateConfigRepository {

    public JsonFxRateConfigRepository(Path filePath) {}

    @Override
    public FxRates load() {
        throw new UnsupportedOperationException("not implemented");
    }
}
