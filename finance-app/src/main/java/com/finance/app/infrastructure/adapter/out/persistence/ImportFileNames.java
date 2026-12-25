package com.finance.app.infrastructure.adapter.out.persistence;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** File-name scheme for per-import snapshot files: {@code <prefix><date>[_<stamp>[-n]].csv}. */
final class ImportFileNames {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmssSSS");
    private static final Pattern ID = Pattern.compile(
            "^(\\d{4}-\\d{2}-\\d{2})(?:_(\\d{8}T\\d{9})(?:-\\d+)?)?$");

    /** @param stamp null for legacy files */
    record Parsed(String id, LocalDate date, LocalDateTime stamp) {}

    private ImportFileNames() {}

    /** Parses a file name such as {@code accounts_2026-12-04_20261225T143012345.csv}; empty if it does not match. */
    static Optional<Parsed> parse(String fileName, String prefix) {
        if (!fileName.startsWith(prefix) || !fileName.endsWith(".csv")) return Optional.empty();
        String id = fileName.substring(prefix.length(), fileName.length() - ".csv".length());
        Matcher m = ID.matcher(id);
        if (!m.matches()) return Optional.empty();
        try {
            LocalDate date = LocalDate.parse(m.group(1));
            LocalDateTime stamp = m.group(2) == null ? null : LocalDateTime.parse(m.group(2), STAMP);
            return Optional.of(new Parsed(id, date, stamp));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    /** Picks an id for a new import such that no file {@code <prefix><id>.csv} exists; appends -2, -3, ... on collision. */
    static String newId(Path dir, LocalDate date, LocalDateTime importedAt, String... prefixes) {
        String base = date + "_" + STAMP.format(importedAt);
        String id = base;
        for (int i = 2; exists(dir, id, prefixes); i++) {
            id = base + "-" + i;
        }
        return id;
    }

    private static boolean exists(Path dir, String id, String[] prefixes) {
        for (String prefix : prefixes) {
            if (Files.exists(dir.resolve(prefix + id + ".csv"))) return true;
        }
        return false;
    }
}
