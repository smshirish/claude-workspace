package com.finance.app.infrastructure.adapter.out.importing;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.time.temporal.TemporalQuery;
import java.util.List;
import java.util.stream.Collectors;

/** Date and date/time patterns accepted by the IBKR Flex imports, tried in configured order. */
public final class ImportDateFormats {

    private final List<DateTimeFormatter> dates;
    private final List<DateTimeFormatter> dateTimes;
    private final String dateHint;
    private final String dateTimeHint;

    public ImportDateFormats(List<String> datePatterns, List<String> dateTimePatterns) {
        this.dates = formatters("date", datePatterns);
        this.dateTimes = formatters("date/time", dateTimePatterns);
        this.dateHint = hint(datePatterns);
        this.dateTimeHint = hint(dateTimePatterns);
    }

    LocalDate parseDate(String raw) { return parse(raw, dates, LocalDate::from); }

    LocalDateTime parseDateTime(String raw) { return parse(raw, dateTimes, LocalDateTime::from); }

    /** Accepted formats for error messages, e.g. "DD/MM/YYYY or YYYY-MM-DD". */
    String dateHint() { return dateHint; }

    String dateTimeHint() { return dateTimeHint; }

    private static <T> T parse(String raw, List<DateTimeFormatter> formatters, TemporalQuery<T> query) {
        DateTimeParseException last = null;
        for (DateTimeFormatter f : formatters) {
            try {
                return f.parse(raw, query);
            } catch (DateTimeParseException e) {
                last = e;
            }
        }
        throw last;
    }

    private static List<DateTimeFormatter> formatters(String kind, List<String> patterns) {
        if (patterns.isEmpty() || patterns.stream().anyMatch(String::isBlank)) {
            throw new IllegalArgumentException("At least one non-blank import " + kind + " format is required");
        }
        // Strict resolving rejects dates like 31/02, but needs 'u' because 'y' requires an era.
        return patterns.stream()
                .map(p -> DateTimeFormatter.ofPattern(p.replace('y', 'u')).withResolverStyle(ResolverStyle.STRICT))
                .toList();
    }

    private static String hint(List<String> patterns) {
        return patterns.stream().map(p -> p.replace('y', 'Y').replace('u', 'Y').replace('d', 'D'))
                .collect(Collectors.joining(" or "));
    }
}
