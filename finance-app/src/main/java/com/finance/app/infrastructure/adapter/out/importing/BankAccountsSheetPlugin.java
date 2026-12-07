package com.finance.app.infrastructure.adapter.out.importing;

import com.finance.app.domain.model.AccountType;
import com.finance.app.domain.model.BankAccount;
import com.finance.app.domain.model.importing.AccountImport;
import com.finance.app.domain.model.importing.ImportDataType;
import com.finance.app.domain.model.importing.ImportError;
import com.finance.app.domain.model.importing.ImportRow;
import com.finance.app.domain.model.importing.ParseResult;
import com.finance.app.domain.port.out.ImportFormatPlugin;
import com.finance.app.infrastructure.adapter.out.importing.CsvImportSupport.Line;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

public class BankAccountsSheetPlugin implements ImportFormatPlugin<AccountImport> {

    private static final List<String> REQUIRED_HEADERS =
            List.of("bank", "acc_no", "amount_chf", "account_currency", "as_of_date");
    private static final DateTimeFormatter DATE_FMT = new DateTimeFormatterBuilder()
            .parseCaseInsensitive().appendPattern("dd-MMM-yy").toFormatter(Locale.ENGLISH);
    private static final String ALLOWED_TYPES = Arrays.stream(AccountType.values())
            .map(Enum::name).collect(Collectors.joining(", "));

    private final Clock clock;

    public BankAccountsSheetPlugin(Clock clock) {
        this.clock = clock;
    }

    @Override public ImportDataType dataType() { return ImportDataType.ACCOUNTS; }

    @Override public String formatName() { return "Bank accounts sheet"; }

    @Override
    public boolean detects(String content) {
        List<Line> lines = CsvImportSupport.readLines(content);
        Line header = CsvImportSupport.firstNonBlank(lines);
        if (header == null) return false;
        return CsvImportSupport.index(header).keySet().containsAll(REQUIRED_HEADERS);
    }

    @Override
    public ParseResult parse(String content) {
        List<Line> lines = CsvImportSupport.readLines(content);
        Line header = CsvImportSupport.firstNonBlank(lines);
        Map<String, Integer> idx = CsvImportSupport.index(header);
        List<ImportError> errors = new ArrayList<>();
        List<ImportRow> rows = new ArrayList<>();
        LocalDate asOf = null;
        LocalDate today = LocalDate.now(clock);

        for (Line line : lines) {
            if (header == null || line.number() <= header.number()) continue;
            if (line.cell(0).isBlank()) continue; // summary row or blank line
            int n = line.number();
            Map<String, String> v = new LinkedHashMap<>();
            v.put("Bank Name", required(line, idx, "bank", "Bank Name", n, errors));
            v.put("Account Number", required(line, idx, "acc_no", "Account Number", n, errors));

            String type = idx.containsKey("accountType") ? line.cell(idx.get("accountType")) : "";
            if (type.isEmpty()) {
                type = AccountType.SAVINGS.name();
            } else if (Arrays.stream(AccountType.values()).noneMatch(t -> t.name().equals(line.cell(idx.get("accountType"))))) {
                errors.add(new ImportError(n, "Account Type",
                        "'" + type + "' is not a valid account type. Allowed values: " + ALLOWED_TYPES));
            }
            v.put("Account Type", type);

            String balance = required(line, idx, "amount_chf", "Balance", n, errors);
            if (!balance.isEmpty() && !CsvImportSupport.isNumber(balance)) {
                errors.add(new ImportError(n, "Balance", "Not a number: '" + balance + "'"));
            }
            v.put("Balance", balance);
            v.put("Currency", required(line, idx, "account_currency", "Currency", n, errors));

            String rawDate = required(line, idx, "as_of_date", "As Of Date", n, errors);
            String dateValue = rawDate;
            if (!rawDate.isEmpty()) {
                try {
                    LocalDate d = LocalDate.parse(rawDate, DATE_FMT);
                    dateValue = d.toString();
                    if (d.isAfter(today)) {
                        errors.add(new ImportError(n, "As Of Date", "Date must not be in the future"));
                    } else if (asOf == null) {
                        asOf = d;
                    } else if (!asOf.equals(d)) {
                        errors.add(new ImportError(n, "As Of Date",
                                "More than one as-of date in file: expected " + asOf + ", found " + d));
                    }
                } catch (DateTimeParseException e) {
                    errors.add(new ImportError(n, "As Of Date",
                            "Invalid date '" + rawDate + "', expected dd-MMM-yy (e.g. 10-Oct-26)"));
                }
            }
            v.put("As Of Date", dateValue);
            rows.add(new ImportRow(n, v));
        }

        if (rows.isEmpty()) errors.add(new ImportError(1, "File", "No accounts found"));
        return new ParseResult(asOf, rows, errors);
    }

    private static String required(Line line, Map<String, Integer> idx, String fileCol, String domainCol,
                                   int n, List<ImportError> errors) {
        Integer i = idx.get(fileCol);
        String v = i == null ? "" : line.cell(i);
        if (v.isEmpty()) errors.add(new ImportError(n, domainCol, "Value is required"));
        return v;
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
        return new AccountImport(parsed.asOfDate(), accounts, true);
    }
}
