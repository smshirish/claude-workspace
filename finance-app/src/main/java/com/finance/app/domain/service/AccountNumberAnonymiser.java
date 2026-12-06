package com.finance.app.domain.service;

import com.finance.app.domain.exception.AccountImportException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AccountNumberAnonymiser {

    private static final Pattern ANON = Pattern.compile("ANON-(\\d{4,})");

    public record Result(Map<String, String> anonToReal, Map<String, String> realToAnon, boolean changed) {}

    public Result assign(Map<String, String> anonToReal, List<String> realNumbers) {
        Map<String, String> a2r = new LinkedHashMap<>(anonToReal);
        Map<String, String> r2a = new LinkedHashMap<>();
        long max = 0;
        for (Map.Entry<String, String> e : anonToReal.entrySet()) {
            Matcher m = ANON.matcher(e.getKey());
            if (!m.matches()) {
                throw new AccountImportException("Invalid anonymisation ID in existing mapping: '" + e.getKey() + "'");
            }
            max = Math.max(max, Long.parseLong(m.group(1)));
            r2a.putIfAbsent(e.getValue(), e.getKey());
        }
        boolean changed = false;
        for (String real : realNumbers) {
            if (r2a.containsKey(real)) continue;
            String id = String.format("ANON-%04d", ++max);
            a2r.put(id, real);
            r2a.put(real, id);
            changed = true;
        }
        return new Result(a2r, r2a, changed);
    }
}
