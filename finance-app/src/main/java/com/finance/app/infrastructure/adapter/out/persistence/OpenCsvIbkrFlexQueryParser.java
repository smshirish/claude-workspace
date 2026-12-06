package com.finance.app.infrastructure.adapter.out.persistence;

import com.finance.app.domain.exception.CsvRowValidationException;
import com.finance.app.domain.exception.CsvSchemaException;
import com.finance.app.domain.model.IbkrPosition;
import com.finance.app.domain.model.IbkrSnapshot;
import com.finance.app.domain.model.IbkrTrade;
import com.finance.app.domain.model.validation.RowValidationError;
import com.finance.app.domain.port.out.IbkrFlexQueryParser;
import com.opencsv.CSVReader;
import com.opencsv.exceptions.CsvException;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class OpenCsvIbkrFlexQueryParser implements IbkrFlexQueryParser {

    private static final String SECTION_OPEN_POSITIONS = "Open Positions";
    private static final String SECTION_TRADES = "Trades";
    private static final String ROW_TYPE_HEADER = "Header";
    private static final String ROW_TYPE_DATA = "Data";

    private static final List<String> REQUIRED_POSITION_COLUMNS = List.of(
            "Symbol", "Description", "Asset Class", "Currency", "Quantity",
            "Cost Basis", "Mark Price", "Position Value", "FIFO Unrealized P&L", "Report Date"
    );
    private static final List<String> REQUIRED_TRADE_COLUMNS = List.of(
            "Symbol", "Date/Time", "Quantity", "T. Price", "Proceeds",
            "Comm/Fee", "FIFO Realized P&L", "Currency"
    );

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DATETIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    public IbkrSnapshot parse(InputStream csv, String filename) {
        List<String[]> rows;
        try (var reader = new CSVReader(new InputStreamReader(csv, StandardCharsets.UTF_8))) {
            rows = reader.readAll();
        } catch (IOException | CsvException e) {
            throw new CsvSchemaException("Failed to read CSV file: " + filename);
        }

        List<String[]> positionRows = new ArrayList<>();
        List<String[]> tradeRows = new ArrayList<>();
        String[] positionHeader = null;
        String[] tradeHeader = null;

        for (String[] row : rows) {
            if (row.length < 2) continue;
            String section = row[0];
            String rowType = row[1];
            if (SECTION_OPEN_POSITIONS.equals(section)) {
                if (ROW_TYPE_HEADER.equals(rowType)) positionHeader = row;
                else if (ROW_TYPE_DATA.equals(rowType)) positionRows.add(row);
            } else if (SECTION_TRADES.equals(section)) {
                if (ROW_TYPE_HEADER.equals(rowType)) tradeHeader = row;
                else if (ROW_TYPE_DATA.equals(rowType)) tradeRows.add(row);
            }
        }

        if (positionHeader == null) {
            throw new CsvSchemaException("Missing required section: " + SECTION_OPEN_POSITIONS);
        }
        if (tradeHeader == null) {
            throw new CsvSchemaException("Missing required section: " + SECTION_TRADES);
        }

        Map<String, Integer> positionIndex = buildIndex(positionHeader);
        validateColumns(positionIndex, REQUIRED_POSITION_COLUMNS, SECTION_OPEN_POSITIONS);

        Map<String, Integer> tradeIndex = buildIndex(tradeHeader);
        validateColumns(tradeIndex, REQUIRED_TRADE_COLUMNS, SECTION_TRADES);

        List<IbkrPosition> positions = parsePositions(positionRows, positionIndex);
        List<IbkrTrade> trades = parseTrades(tradeRows, tradeIndex);

        LocalDate reportDate = positions.isEmpty()
                ? LocalDate.now()
                : positions.get(0).reportDate();

        return new IbkrSnapshot(reportDate, positions, trades);
    }

    private Map<String, Integer> buildIndex(String[] header) {
        Map<String, Integer> index = new HashMap<>();
        for (int i = 2; i < header.length; i++) {
            index.put(header[i], i);
        }
        return index;
    }

    private void validateColumns(Map<String, Integer> index, List<String> required, String section) {
        for (String col : required) {
            if (!index.containsKey(col)) {
                throw new CsvSchemaException("Missing required column '" + col + "' in section: " + section);
            }
        }
    }

    private List<IbkrPosition> parsePositions(List<String[]> rows, Map<String, Integer> idx) {
        List<RowValidationError> errors = new ArrayList<>();
        List<IbkrPosition> result = new ArrayList<>();
        int dataRowNumber = 1;
        for (String[] row : rows) {
            try {
                result.add(new IbkrPosition(
                        col(row, idx, "Symbol"),
                        col(row, idx, "Description"),
                        col(row, idx, "Asset Class"),
                        col(row, idx, "Currency"),
                        decimalChecked(row, idx, "Quantity", dataRowNumber, errors),
                        decimalChecked(row, idx, "Cost Basis", dataRowNumber, errors),
                        decimalChecked(row, idx, "Mark Price", dataRowNumber, errors),
                        decimalChecked(row, idx, "Position Value", dataRowNumber, errors),
                        decimalChecked(row, idx, "FIFO Unrealized P&L", dataRowNumber, errors),
                        LocalDate.parse(col(row, idx, "Report Date"), DATE_FMT)
                ));
            } catch (CsvRowValidationException e) {
                errors.addAll(e.getRowErrors());
            }
            dataRowNumber++;
        }
        if (!errors.isEmpty()) throw new CsvRowValidationException(errors);
        return result;
    }

    private List<IbkrTrade> parseTrades(List<String[]> rows, Map<String, Integer> idx) {
        List<RowValidationError> errors = new ArrayList<>();
        List<IbkrTrade> result = new ArrayList<>();
        int dataRowNumber = 1;
        for (String[] row : rows) {
            try {
                result.add(new IbkrTrade(
                        col(row, idx, "Symbol"),
                        LocalDateTime.parse(col(row, idx, "Date/Time"), DATETIME_FMT),
                        decimalChecked(row, idx, "Quantity", dataRowNumber, errors),
                        decimalChecked(row, idx, "T. Price", dataRowNumber, errors),
                        decimalChecked(row, idx, "Proceeds", dataRowNumber, errors),
                        decimalChecked(row, idx, "Comm/Fee", dataRowNumber, errors),
                        decimalChecked(row, idx, "FIFO Realized P&L", dataRowNumber, errors),
                        col(row, idx, "Currency")
                ));
            } catch (CsvRowValidationException e) {
                errors.addAll(e.getRowErrors());
            }
            dataRowNumber++;
        }
        if (!errors.isEmpty()) throw new CsvRowValidationException(errors);
        return result;
    }

    private String col(String[] row, Map<String, Integer> idx, String column) {
        Integer i = idx.get(column);
        return (i != null && i < row.length) ? row[i] : "";
    }

    private BigDecimal decimal(String[] row, Map<String, Integer> idx, String column) {
        return new BigDecimal(col(row, idx, column));
    }

    private BigDecimal decimalChecked(String[] row, Map<String, Integer> idx, String column,
                                       int rowNum, List<RowValidationError> errors) {
        String val = col(row, idx, column);
        try {
            return new BigDecimal(val);
        } catch (NumberFormatException e) {
            errors.add(new RowValidationError(rowNum, column, "Not a valid number: " + val));
            throw new CsvRowValidationException(errors);
        }
    }
}
