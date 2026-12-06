package com.finance.app.testsupport;

import com.finance.app.domain.model.IbkrTrade;
import com.finance.app.domain.model.importing.ImportDataType;
import com.finance.app.domain.model.importing.ImportError;
import com.finance.app.domain.model.importing.ImportRow;
import com.finance.app.domain.model.importing.ParseResult;

import java.lang.reflect.Constructor;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Reflection access to #21 additions on existing production types (ImportDataType.TRADES, IbkrTrade.tradeId,
 * ParseResult.dateRange) so tests compile before the dev stage and fail at runtime instead.
 */
public final class TradeTestSupport {
    private TradeTestSupport() {}

    public static ImportDataType trades() {
        return ImportDataType.valueOf("TRADES");
    }

    public static IbkrTrade trade(String symbol, LocalDateTime dt, String qty, String price, String proceeds,
                                  String commission, String pnl, String currency, String tradeId) {
        try {
            Constructor<IbkrTrade> c = IbkrTrade.class.getConstructor(String.class, LocalDateTime.class,
                    BigDecimal.class, BigDecimal.class, BigDecimal.class, BigDecimal.class, BigDecimal.class,
                    String.class, String.class);
            return c.newInstance(symbol, dt, new BigDecimal(qty), new BigDecimal(price), new BigDecimal(proceeds),
                    new BigDecimal(commission), new BigDecimal(pnl), currency, tradeId);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("IbkrTrade has no 9-arg constructor with tradeId: " + e, e);
        }
    }

    /** Simple trade keyed on the four duplicate fields. */
    public static IbkrTrade trade(String symbol, LocalDateTime dt, String qty, String price, String tradeId) {
        return trade(symbol, dt, qty, price, "1", "-1", "0", "USD", tradeId);
    }

    public static String tradeId(IbkrTrade t) {
        try {
            return (String) IbkrTrade.class.getMethod("tradeId").invoke(t);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("IbkrTrade has no tradeId(): " + e, e);
        }
    }

    public static Object dateRange(Object holder) {
        try {
            return holder.getClass().getMethod("dateRange").invoke(holder);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("no dateRange() on " + holder.getClass().getSimpleName() + ": " + e, e);
        }
    }

    public static LocalDate rangeFrom(Object range) { return (LocalDate) call(range, "from"); }
    public static LocalDate rangeTo(Object range) { return (LocalDate) call(range, "to"); }

    private static Object call(Object o, String m) {
        try {
            return o.getClass().getMethod(m).invoke(o);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** ImportPreview with a dateRange (7th component). */
    public static com.finance.app.domain.model.importing.ImportPreview preview(
            ImportDataType type, String format, LocalDate asOf, List<ImportRow> rows,
            List<ImportError> errors, Object dateRange) {
        try {
            Class<?> dr = Class.forName("com.finance.app.domain.model.importing.DateRange");
            return com.finance.app.domain.model.importing.ImportPreview.class
                    .getConstructor(ImportDataType.class, String.class, LocalDate.class, List.class, List.class,
                            List.class, dr)
                    .newInstance(type, format, asOf, type.columns(), rows, errors, dateRange);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("ImportPreview has no 7-arg constructor with dateRange: " + e, e);
        }
    }

    /** ParseResult with a dateRange (5th component). */
    public static ParseResult parseResult(LocalDate asOf, List<ImportRow> rows, List<ImportError> errors,
                                          Object extra, Object dateRange) {
        try {
            Class<?> dr = Class.forName("com.finance.app.domain.model.importing.DateRange");
            return ParseResult.class.getConstructor(LocalDate.class, List.class, List.class, Object.class, dr)
                    .newInstance(asOf, rows, errors, extra, dateRange);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("ParseResult has no 5-arg constructor with dateRange: " + e, e);
        }
    }
}
