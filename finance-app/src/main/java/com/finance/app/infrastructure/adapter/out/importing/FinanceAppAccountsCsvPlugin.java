package com.finance.app.infrastructure.adapter.out.importing;

import com.finance.app.domain.exception.CsvSchemaException;
import com.finance.app.domain.model.AccountType;
import com.finance.app.domain.model.BankAccount;
import com.finance.app.domain.model.importing.AccountImport;
import com.finance.app.domain.model.importing.ImportDataType;
import com.finance.app.domain.model.importing.ImportError;
import com.finance.app.domain.model.importing.ImportRow;
import com.finance.app.domain.model.importing.ParseResult;
import com.finance.app.domain.model.validation.RowValidationError;
import com.finance.app.domain.port.out.ImportFormatPlugin;
import com.finance.app.domain.service.AccountCsvRowValidator;
import com.finance.app.domain.service.AccountCsvSchemaValidator;
import com.finance.app.infrastructure.adapter.out.importing.CsvImportSupport.Line;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class FinanceAppAccountsCsvPlugin implements ImportFormatPlugin<AccountImport> {

    private static final Map<String, String> DOMAIN_COLUMN = Map.of(
            "bankName", "Bank Name", "accountNumber", "Account Number", "accountType", "Account Type",
            "balance", "Balance", "currency", "Currency", "asOfDate", "As Of Date");

    private final AccountCsvSchemaValidator schemaValidator = new AccountCsvSchemaValidator();
    private final AccountCsvRowValidator rowValidator;

    public FinanceAppAccountsCsvPlugin(Clock clock) {
        this.rowValidator = new AccountCsvRowValidator(clock);
    }

    @Override public ImportDataType dataType() { return ImportDataType.ACCOUNTS; }

    @Override public String formatName() { return "Finance App accounts CSV"; }

    @Override
    public boolean detects(String content) {
        Line header = CsvImportSupport.firstNonBlank(CsvImportSupport.readLines(content));
        if (header == null) return false;
        String[] cells = new String[header.cells().length];
        for (int i = 0; i < cells.length; i++) cells[i] = header.cell(i);
        try {
            schemaValidator.validate(cells);
            return true;
        } catch (CsvSchemaException e) {
            return false;
        }
    }

    @Override
    public ParseResult parse(String content) {
        List<Line> lines = CsvImportSupport.readLines(content);
        Line header = CsvImportSupport.firstNonBlank(lines);
        List<ImportError> errors = new ArrayList<>();
        List<ImportRow> rows = new ArrayList<>();
        List<String> cols = ImportDataType.ACCOUNTS.columns();
        LocalDate asOf = null;

        for (Line line : lines) {
            if (header == null || line.number() <= header.number()) continue;
            boolean blank = true;
            for (String c : line.cells()) if (!c.isBlank()) { blank = false; break; }
            if (blank) continue;

            int n = line.number();
            String[] cells = new String[6];
            for (int i = 0; i < 6; i++) cells[i] = line.cell(i);
            boolean dateProblem = false;
            for (RowValidationError e : rowValidator.validate(List.<String[]>of(cells))) {
                errors.add(new ImportError(n, DOMAIN_COLUMN.getOrDefault(e.column(), e.column()), e.message()));
                if (e.column().equals("asOfDate")) dateProblem = true;
            }
            Map<String, String> values = new LinkedHashMap<>();
            for (int i = 0; i < 6; i++) values.put(cols.get(i), cells[i]);
            rows.add(new ImportRow(n, values));

            if (dateProblem) continue; // already reported for this cell
            try {
                LocalDate d = LocalDate.parse(cells[5]);
                if (asOf == null) {
                    asOf = d;
                } else if (!asOf.equals(d)) {
                    errors.add(new ImportError(n, "As Of Date",
                            "More than one as-of date in file: expected " + asOf + ", found " + d));
                }
            } catch (DateTimeParseException ignored) {
                // reported by the row validator
            }
        }

        if (rows.isEmpty()) errors.add(new ImportError(1, "File", "No accounts found"));
        return new ParseResult(asOf, rows, errors);
    }

    @Override
    public AccountImport map(ParseResult parsed) {
        List<BankAccount> accounts = new ArrayList<>();
        for (ImportRow r : parsed.rows()) {
            Map<String, String> v = r.values();
            accounts.add(BankAccount.create(v.get("Bank Name"), v.get("Account Number"),
                    AccountType.valueOf(v.get("Account Type")), new BigDecimal(v.get("Balance")),
                    v.get("Currency"), parsed.asOfDate()));
        }
        return new AccountImport(parsed.asOfDate(), accounts, false);
    }
}
