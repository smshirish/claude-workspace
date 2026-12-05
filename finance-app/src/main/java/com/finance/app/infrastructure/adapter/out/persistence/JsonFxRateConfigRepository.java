package com.finance.app.infrastructure.adapter.out.persistence;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finance.app.domain.model.FxRates;
import com.finance.app.domain.port.out.FxRateConfigRepository;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

public class JsonFxRateConfigRepository implements FxRateConfigRepository {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final Path filePath;

    public JsonFxRateConfigRepository(Path filePath) {
        this.filePath = filePath;
    }

    @Override
    public FxRates load() {
        if (!Files.exists(filePath)) return FxRates.empty();
        try {
            Map<String, BigDecimal> raw = MAPPER.readValue(filePath.toFile(),
                    new TypeReference<Map<String, BigDecimal>>() {});
            return FxRates.of(raw);
        } catch (Exception e) {
            return FxRates.empty();
        }
    }
}
