package com.finance.app.infrastructure.adapter.out.importing;

import com.finance.app.domain.model.CurrencyPair;
import com.finance.app.domain.model.IbkrFxRate;
import com.finance.app.domain.model.importing.ImportError;
import com.finance.app.infrastructure.adapter.out.importing.CsvImportSupport.Line;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Parses the RATE section of the IBKR Flex Query: latest rate per configured pair. */
final class IbkrRateSection {

    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);
    private static final List<String> COLUMNS = List.of("Date/Time", "FromCurrency", "ToCurrency", "Rate");

    private IbkrRateSection() {}

    static List<IbkrFxRate> parse(Line header, List<Line> data, List<CurrencyPair> pairs, List<ImportError> errors) {
        if (header == null) {
            if (!data.isEmpty()) {
                errors.add(new ImportError(data.get(0).number(), "RATE", "RATE data without header"));
            }
            return List.of();
        }
        Map<String, Integer> idx = CsvImportSupport.index(header);
        List<String> missing = COLUMNS.stream().filter(c -> !idx.containsKey(c)).toList();
        if (!missing.isEmpty()) {
            missing.forEach(c -> errors.add(new ImportError(header.number(), c, "Missing column")));
            return List.of();
        }
        Map<CurrencyPair, IbkrFxRate> latest = new LinkedHashMap<>();
        for (Line line : data) {
            CurrencyPair pair = new CurrencyPair(
                    line.cell(idx.get("FromCurrency")), line.cell(idx.get("ToCurrency")));
            if (!pairs.contains(pair)) continue;
            LocalDate date = date(line, line.cell(idx.get("Date/Time")), errors);
            BigDecimal rate = rate(line, line.cell(idx.get("Rate")), errors);
            if (date == null || rate == null) continue;
            IbkrFxRate previous = latest.get(pair);
            if (previous == null || !date.isBefore(previous.date())) {
                latest.put(pair, new IbkrFxRate(pair.from(), pair.to(), date, rate));
            }
        }
        return List.copyOf(latest.values());
    }

    private static LocalDate date(Line line, String raw, List<ImportError> errors) {
        try {
            return LocalDate.parse(raw, DATE_FMT);
        } catch (DateTimeParseException e) {
            errors.add(new ImportError(line.number(), "Date/Time", "Invalid date '" + raw + "', expected DD/MM/YYYY"));
            return null;
        }
    }

    private static BigDecimal rate(Line line, String raw, List<ImportError> errors) {
        if (!CsvImportSupport.isNumber(raw)) {
            errors.add(new ImportError(line.number(), "Rate", "Not a number: '" + raw + "'"));
            return null;
        }
        BigDecimal value = new BigDecimal(raw);
        if (value.signum() <= 0) {
            errors.add(new ImportError(line.number(), "Rate", "Rate must be > 0"));
            return null;
        }
        return value;
    }
}
