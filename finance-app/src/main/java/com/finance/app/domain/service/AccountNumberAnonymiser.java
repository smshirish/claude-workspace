package com.finance.app.domain.service;

import java.util.List;
import java.util.Map;

public class AccountNumberAnonymiser {

    public record Result(Map<String, String> anonToReal, Map<String, String> realToAnon, boolean changed) {}

    public Result assign(Map<String, String> anonToReal, List<String> realNumbers) {
        throw new UnsupportedOperationException("not implemented");
    }
}
