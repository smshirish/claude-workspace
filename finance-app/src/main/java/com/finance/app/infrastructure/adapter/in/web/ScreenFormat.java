package com.finance.app.infrastructure.adapter.in.web;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Screen formatting rules (ADR-0007), used by templates as {@code @fmt}. Null renders as empty. */
@Component("fmt")
public class ScreenFormat {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    public String amount(BigDecimal value) {
        return decimal(value, "#,##0.00");
    }

    public String fxRate(BigDecimal value) {
        return decimal(value, "0.0000");
    }

    public String quantity(BigDecimal value) {
        return value == null ? "" : value.toPlainString();
    }

    public String date(LocalDate value) {
        return value == null ? "" : DATE.format(value);
    }

    public String dateTime(LocalDateTime value) {
        return value == null ? "" : DATE_TIME.format(value);
    }

    public String currency(String code) {
        return code == null ? "" : code.toUpperCase(Locale.ROOT);
    }

    // DecimalFormat is not thread-safe, so one per call
    private static String decimal(BigDecimal value, String pattern) {
        if (value == null) {
            return "";
        }
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.ROOT);
        symbols.setGroupingSeparator('\'');
        DecimalFormat format = new DecimalFormat(pattern, symbols);
        format.setRoundingMode(RoundingMode.HALF_UP);
        return format.format(value);
    }
}
