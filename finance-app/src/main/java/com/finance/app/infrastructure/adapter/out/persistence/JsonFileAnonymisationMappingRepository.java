package com.finance.app.infrastructure.adapter.out.persistence;

import com.finance.app.domain.port.out.AnonymisationMappingRepository;

import java.util.Map;

public class JsonFileAnonymisationMappingRepository implements AnonymisationMappingRepository {

    public JsonFileAnonymisationMappingRepository(String path) {
        throw new UnsupportedOperationException("not implemented");
    }

    @Override
    public Map<String, String> load() {
        throw new UnsupportedOperationException("not implemented");
    }

    @Override
    public void save(Map<String, String> anonToReal) {
        throw new UnsupportedOperationException("not implemented");
    }
}
