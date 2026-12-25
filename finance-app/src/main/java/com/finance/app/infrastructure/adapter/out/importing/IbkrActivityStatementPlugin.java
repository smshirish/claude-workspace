package com.finance.app.infrastructure.adapter.out.importing;

import com.finance.app.domain.model.IbkrSnapshot;
import com.finance.app.domain.model.IbkrTrade;
import com.finance.app.domain.model.importing.ImportDataType;
import com.finance.app.domain.model.importing.ImportError;
import com.finance.app.domain.model.importing.ParseResult;
import com.finance.app.domain.port.out.ImportFormatPlugin;
import com.finance.app.infrastructure.adapter.out.importing.CsvImportSupport.Line;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class IbkrActivityStatementPlugin implements ImportFormatPlugin<IbkrSnapshot> {

    private static final String OPEN_POSITIONS = "Open Positions";
    private static final String TRADES = "Trades";
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DATETIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final Map<String, String> COLUMNS = new LinkedHashMap<>();
    static {
        for (String c : List.of("Symbol", "Description", "Asset Class", "Currency", "Quantity",
                "Cost Basis", "Mark Price", "Position Value")) {
            COLUMNS.put(c, c);
        }
        COLUMNS.put("Unrealized P&L", "FIFO Unrealized P&L");
        COLUMNS.put("Report Date", "Report Date");
    }

    private static final List<String> TRADE_COLUMNS = List.of("Symbol", "Date/Time", "Quantity", "T. Price",
            "Proceeds", "Comm/Fee", "FIFO Realized P&L", "Currency");
    private static final List<String> TRADE_NUMERIC = List.of("Quantity", "T. Price", "Proceeds",
            "Comm/Fee", "FIFO Realized P&L");

    @Override public ImportDataType dataType() { return ImportDataType.PORTFOLIO; }

    @Override public String formatName() { return "IBKR Activity Statement"; }

    @Override
    public boolean detects(String content) {
        Line first = CsvImportSupport.firstNonBlank(CsvImportSupport.readLines(content));
        return first != null && first.is(OPEN_POSITIONS, "Header");
    }

    @Override
    public ParseResult parse(String content) {
        Line posHeader = null;
        Line tradeHeader = null;
        List<Line> posData = new ArrayList<>();
        List<Line> tradeData = new ArrayList<>();
        for (Line line : CsvImportSupport.readLines(content)) {
            if (line.is(OPEN_POSITIONS, "Header")) {
                if (posHeader == null) posHeader = line;
            } else if (line.is(OPEN_POSITIONS, "Data")) {
                posData.add(line);
            } else if (line.is(TRADES, "Header")) {
                if (tradeHeader == null) tradeHeader = line;
            } else if (line.is(TRADES, "Data")) {
                tradeData.add(line);
            }
        }
        List<ImportError> errors = new ArrayList<>();
        List<IbkrTrade> trades = tradeHeader == null ? List.of() : parseTrades(tradeHeader, tradeData, errors);
        return CsvImportSupport.positions(posHeader, posData, COLUMNS,
                raw -> LocalDate.parse(raw, DATE_FMT), "YYYY-MM-DD", errors, trades);
    }

    private List<IbkrTrade> parseTrades(Line header, List<Line> data, List<ImportError> errors) {
        Map<String, Integer> idx = CsvImportSupport.index(header);
        boolean complete = true;
        for (String col : TRADE_COLUMNS) {
            if (!idx.containsKey(col)) {
                errors.add(new ImportError(header.number(), col, "Required column missing"));
                complete = false;
            }
        }
        if (!complete) return List.of();
        List<IbkrTrade> trades = new ArrayList<>();
        for (Line line : data) {
            boolean ok = true;
            Map<String, String> v = new LinkedHashMap<>();
            for (String col : TRADE_COLUMNS) {
                String raw = line.cell(idx.get(col));
                v.put(col, raw);
                if (raw.isEmpty()) {
                    errors.add(new ImportError(line.number(), col, "Value is required"));
                    ok = false;
                } else if (TRADE_NUMERIC.contains(col) && !CsvImportSupport.isNumber(raw)) {
                    errors.add(new ImportError(line.number(), col, "Not a number: '" + raw + "'"));
                    ok = false;
                }
            }
            LocalDateTime dt = null;
            if (!v.get("Date/Time").isEmpty()) {
                try {
                    dt = LocalDateTime.parse(v.get("Date/Time"), DATETIME_FMT);
                } catch (DateTimeParseException e) {
                    errors.add(new ImportError(line.number(), "Date/Time",
                            "Invalid date '" + v.get("Date/Time") + "', expected YYYY-MM-DD HH:MM:SS"));
                    ok = false;
                }
            }
            if (ok) {
                trades.add(new IbkrTrade(v.get("Symbol"), dt, new BigDecimal(v.get("Quantity")),
                        new BigDecimal(v.get("T. Price")), new BigDecimal(v.get("Proceeds")),
                        new BigDecimal(v.get("Comm/Fee")), new BigDecimal(v.get("FIFO Realized P&L")),
                        v.get("Currency")));
            }
        }
        return trades;
    }

    @Override
    @SuppressWarnings("unchecked")
    public IbkrSnapshot map(ParseResult parsed) {
        var positions = parsed.rows().stream().map(CsvImportSupport::toPosition).toList();
        List<IbkrTrade> trades = parsed.extra() instanceof List<?> l ? (List<IbkrTrade>) l : List.of();
        return new IbkrSnapshot(parsed.asOfDate(), positions, trades);
    }
}
