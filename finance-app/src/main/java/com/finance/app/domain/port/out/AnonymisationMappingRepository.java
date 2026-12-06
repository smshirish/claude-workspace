package com.finance.app.domain.port.out;

import java.util.Map;

public interface AnonymisationMappingRepository {
    Map<String, String> load();
    void save(Map<String, String> anonToReal);
}
