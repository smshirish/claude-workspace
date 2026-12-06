package com.finance.app.infrastructure.adapter.out.importing;

import com.finance.app.domain.model.IbkrTrade;
import com.finance.app.domain.model.importing.DateRange;
import com.finance.app.domain.model.importing.ImportDataType;
import com.finance.app.domain.model.importing.ImportError;
import com.finance.app.domain.model.importing.ImportRow;
import com.finance.app.domain.model.importing.ParseResult;
import com.finance.app.domain.port.out.ImportFormatPlugin;
import com.finance.app.infrastructure.adapter.out.importing.CsvImportSupport.Line;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class IbkrFlexTradesPlugin implements ImportFormatPlugin<List<IbkrTrade>> {

    static final String HEADER =
            "Symbol,DateTime,Quantity,TradePrice,Proceeds,IBCommission,FifoPnlRealized,CurrencyPrimary,TradeID";
    private static final DateTimeFormatter IN =
            DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm").withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter OUT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final String DATE_TIME = "Date/Time";
    private static final String TRADE_ID = "Trade ID";

    @Override public ImportDataType dataType() { return ImportDataType.TRADES; }

    @Override public String formatName() { return "IBKR Flex Query Trades"; }

    @Override
    public boolean detects(String content) {
        if (content == null) return false;
        String text = content.startsWith("﻿") ? content.substring(1) : content;
        int nl = text.indexOf('\n');
        String first = nl < 0 ? text : text.substring(0, nl);
        if (first.endsWith("\r")) first = first.substring(0, first.length() - 1);
        return first.equals(HEADER);
    }

    @Override
    public ParseResult parse(String content) {
        List<Line> lines = CsvImportSupport.readLines(content);
        List<ImportError> errors = new ArrayList<>();
        List<ImportRow> rows = new ArrayList<>();
        List<IbkrTrade> trades = new ArrayList<>();
        Map<String, Integer> seenIds = new HashMap<>();
        LocalDateTime min = null;
        LocalDateTime max = null;
        List<String> cols = ImportDataType.TRADES.columns();

        for (int li = 1; li < lines.size(); li++) {
            Line line = lines.get(li);
            if (line.cell(0).equals("Date/Time") && line.cell(1).equals("FromCurrency")
                    && line.cell(2).equals("ToCurrency") && line.cell(3).equals("Rate")) {
                break;
            }
            boolean blank = true;
            for (String c : line.cells()) if (!c.isBlank()) { blank = false; break; }
            if (blank) continue;

            int row = line.number();
            boolean rowOk = true;
            Map<String, String> values = new LinkedHashMap<>();
            BigDecimal[] nums = new BigDecimal[9];
            LocalDateTime dt = null;
            for (int i = 0; i < cols.size(); i++) {
                String col = cols.get(i);
                String raw = line.cell(i);
                String value = raw;
                if (raw.isEmpty()) {
                    errors.add(new ImportError(row, col, "Value is required"));
                    rowOk = false;
                } else if (col.equals(DATE_TIME)) {
                    try {
                        dt = LocalDateTime.parse(raw, IN);
                        value = dt.format(OUT);
                        if (min == null || dt.isBefore(min)) min = dt;
                        if (max == null || dt.isAfter(max)) max = dt;
                    } catch (DateTimeParseException e) {
                        errors.add(new ImportError(row, col,
                                "Invalid date/time '" + raw + "', expected DD/MM/YYYY HH:mm"));
                        rowOk = false;
                    }
                } else if (i >= 2 && i <= 6) {
                    try {
                        nums[i] = new BigDecimal(raw);
                    } catch (NumberFormatException e) {
                        errors.add(new ImportError(row, col, "Not a number: '" + raw + "'"));
                        rowOk = false;
                    }
                } else if (col.equals(TRADE_ID)) {
                    Integer first = seenIds.putIfAbsent(raw, row);
                    if (first != null) {
                        errors.add(new ImportError(row, col,
                                "Duplicate Trade ID '" + raw + "' (first on row " + first + ")"));
                        rowOk = false;
                    }
                }
                values.put(col, value);
            }
            rows.add(new ImportRow(row, values));
            if (rowOk) {
                trades.add(new IbkrTrade(line.cell(0), dt, nums[2], nums[3], nums[4], nums[5], nums[6],
                        line.cell(7), line.cell(8)));
            }
        }

        if (rows.isEmpty()) {
            errors.add(new ImportError(1, "File", "No trades found"));
        }
        LocalDate asOf = max == null ? null : max.toLocalDate();
        DateRange range = max == null ? null : new DateRange(min.toLocalDate(), max.toLocalDate());
        return new ParseResult(asOf, rows, errors, errors.isEmpty() ? List.copyOf(trades) : null, range);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<IbkrTrade> map(ParseResult parsed) {
        return (List<IbkrTrade>) parsed.extra();
    }
}
