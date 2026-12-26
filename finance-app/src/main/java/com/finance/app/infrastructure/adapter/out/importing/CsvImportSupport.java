package com.finance.app.infrastructure.adapter.out.importing;

import com.finance.app.domain.model.Holding;
import com.finance.app.domain.model.IbkrSnapshot;
import com.finance.app.domain.model.importing.ImportDataType;
import com.finance.app.domain.model.importing.ImportError;
import com.finance.app.domain.model.importing.ImportRow;
import com.finance.app.domain.model.importing.ParseResult;
import com.opencsv.CSVReader;

import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Shared CSV reading and validation for the Portfolio import plugins. */
final class CsvImportSupport {

    static final String REPORT_DATE = "Report Date";
    private static final List<String> NUMERIC =
            List.of("Quantity", "Cost Basis", "Mark Price", "Position Value", "Unrealized P&L");

    private CsvImportSupport() {}

    /** One CSV record with its 1-based line number. */
    record Line(int number, String[] cells) {
        String cell(int i) { return i >= 0 && i < cells.length ? cells[i].trim() : ""; }
        boolean is(String c0, String c1) { return cell(0).equals(c0) && cell(1).equals(c1); }
    }

    static List<Line> readLines(String content) {
        String text = content == null ? "" : content;
        if (text.startsWith("﻿")) text = text.substring(1);
        List<Line> lines = new ArrayList<>();
        try (CSVReader reader = new CSVReader(new StringReader(text))) {
            String[] row;
            int n = 0;
            while ((row = reader.readNext()) != null) {
                n++;
                lines.add(new Line(n, row));
            }
        } catch (IOException | com.opencsv.exceptions.CsvValidationException e) {
            // unreadable remainder: return what was read
        }
        return lines;
    }

    /** First record that is not blank, or null. */
    static Line firstNonBlank(List<Line> lines) {
        for (Line l : lines) {
            if (l.cells().length > 1 || (l.cells().length == 1 && !l.cells()[0].isBlank())) return l;
        }
        return null;
    }

    static Map<String, Integer> index(Line header) {
        Map<String, Integer> idx = new HashMap<>();
        if (header == null) return idx;
        for (int i = 0; i < header.cells().length; i++) idx.putIfAbsent(header.cell(i), i);
        return idx;
    }

    /**
     * Validates and maps position rows to domain columns.
     *
     * @param domainToFile domain column name to file column name, in domain column order
     */
    static ParseResult positions(Line header, List<Line> data, Map<String, String> domainToFile,
                                 Function<String, LocalDate> dateParser, String dateHint, List<ImportError> errors,
                                 Object extra) {
        Map<String, Integer> idx = index(header);
        int headerLine = header == null ? 1 : header.number();
        for (var e : domainToFile.entrySet()) {
            if (!idx.containsKey(e.getValue())) {
                errors.add(new ImportError(headerLine, e.getKey(), "Required column missing"));
            }
        }
        List<ImportRow> rows = new ArrayList<>();
        LocalDate asOf = null;
        boolean first = true;
        for (Line line : data) {
            Map<String, String> values = new LinkedHashMap<>();
            for (String domain : ImportDataType.PORTFOLIO.columns()) {
                Integer i = idx.get(domainToFile.get(domain));
                String raw = i == null ? "" : line.cell(i);
                String value = raw;
                if (i != null) {
                    if (raw.isEmpty()) {
                        errors.add(new ImportError(line.number(), domain, "Value is required"));
                    } else if (NUMERIC.contains(domain)) {
                        if (!isNumber(raw)) {
                            errors.add(new ImportError(line.number(), domain, "Not a number: '" + raw + "'"));
                        }
                    } else if (REPORT_DATE.equals(domain)) {
                        try {
                            LocalDate d = dateParser.apply(raw);
                            value = d.toString();
                            if (first) asOf = d;
                        } catch (DateTimeParseException ex) {
                            errors.add(new ImportError(line.number(), domain,
                                    "Invalid date '" + raw + "', expected " + dateHint));
                        }
                    }
                }
                values.put(domain, value);
            }
            first = false;
            rows.add(new ImportRow(line.number(), values));
        }
        return new ParseResult(asOf, rows, errors, extra);
    }

    static boolean isNumber(String s) {
        try {
            new BigDecimal(s);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    static Holding toHolding(ImportRow row) {
        Map<String, String> v = row.values();
        return new Holding(IbkrSnapshot.PLATFORM, v.get("Symbol"), v.get("Description"), v.get("Asset Class"), v.get("Currency"),
                new BigDecimal(v.get("Quantity")), new BigDecimal(v.get("Cost Basis")),
                new BigDecimal(v.get("Mark Price")), new BigDecimal(v.get("Position Value")),
                new BigDecimal(v.get("Unrealized P&L")), LocalDate.parse(v.get(REPORT_DATE)));
    }
}
