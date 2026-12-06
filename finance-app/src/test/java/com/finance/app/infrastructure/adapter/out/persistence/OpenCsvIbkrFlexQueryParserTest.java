package com.finance.app.infrastructure.adapter.out.persistence;

import com.finance.app.domain.exception.CsvRowValidationException;
import com.finance.app.domain.exception.CsvSchemaException;
import com.finance.app.domain.model.IbkrSnapshot;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.*;

class OpenCsvIbkrFlexQueryParserTest {

    private final OpenCsvIbkrFlexQueryParser sut = new OpenCsvIbkrFlexQueryParser();

    // T.PARSER1
    @Test
    void parse_validTwoSectionCsv_returnsIbkrSnapshotWithPositionsAndTrades() {
        var csv = """
                "Open Positions","Header","Symbol","Description","Asset Class","Currency","Quantity","Cost Basis","Mark Price","Position Value","FIFO Unrealized P&L","Report Date"
                "Open Positions","Data","AAPL","Apple Inc","STK","USD","10","1500.00","170.00","1700.00","200.00","2024-12-01"
                "Trades","Header","Symbol","Date/Time","Quantity","T. Price","Proceeds","Comm/Fee","FIFO Realized P&L","Currency"
                "Trades","Data","MSFT","2024-11-15 10:30:00","5","400.00","2000.00","-5.00","150.00","USD"
                """;

        IbkrSnapshot snapshot = sut.parse(toStream(csv), "test.csv");

        assertThat(snapshot.positions()).hasSize(1);
        assertThat(snapshot.positions().get(0).symbol()).isEqualTo("AAPL");
        assertThat(snapshot.positions().get(0).currency()).isEqualTo("USD");
        assertThat(snapshot.trades()).hasSize(1);
        assertThat(snapshot.trades().get(0).symbol()).isEqualTo("MSFT");
    }

    // T.PARSER2
    @Test
    void parse_missingOpenPositionsSection_throwsCsvSchemaException() {
        var csv = """
                "Trades","Header","Symbol","Date/Time","Quantity","T. Price","Proceeds","Comm/Fee","FIFO Realized P&L","Currency"
                "Trades","Data","MSFT","2024-11-15 10:30:00","5","400.00","2000.00","-5.00","150.00","USD"
                """;

        assertThatThrownBy(() -> sut.parse(toStream(csv), "test.csv"))
                .isInstanceOf(CsvSchemaException.class);
    }

    // T.PARSER3
    @Test
    void parse_missingTradesSection_throwsCsvSchemaException() {
        var csv = """
                "Open Positions","Header","Symbol","Description","Asset Class","Currency","Quantity","Cost Basis","Mark Price","Position Value","FIFO Unrealized P&L","Report Date"
                "Open Positions","Data","AAPL","Apple Inc","STK","USD","10","1500.00","170.00","1700.00","200.00","2024-12-01"
                """;

        assertThatThrownBy(() -> sut.parse(toStream(csv), "test.csv"))
                .isInstanceOf(CsvSchemaException.class);
    }

    // T.PARSER4
    @Test
    void parse_openPositionsMissingRequiredColumn_throwsCsvSchemaException() {
        var csv = """
                "Open Positions","Header","Symbol","Description","Asset Class","Currency","Quantity","Cost Basis"
                "Open Positions","Data","AAPL","Apple Inc","STK","USD","10","1500.00"
                "Trades","Header","Symbol","Date/Time","Quantity","T. Price","Proceeds","Comm/Fee","FIFO Realized P&L","Currency"
                "Trades","Data","MSFT","2024-11-15 10:30:00","5","400.00","2000.00","-5.00","150.00","USD"
                """;

        assertThatThrownBy(() -> sut.parse(toStream(csv), "test.csv"))
                .isInstanceOf(CsvSchemaException.class);
    }

    // T.PARSER5
    @Test
    void parse_tradeRowWithUnparseableQuantity_throwsCsvRowValidationException() {
        var csv = """
                "Open Positions","Header","Symbol","Description","Asset Class","Currency","Quantity","Cost Basis","Mark Price","Position Value","FIFO Unrealized P&L","Report Date"
                "Open Positions","Data","AAPL","Apple Inc","STK","USD","10","1500.00","170.00","1700.00","200.00","2024-12-01"
                "Trades","Header","Symbol","Date/Time","Quantity","T. Price","Proceeds","Comm/Fee","FIFO Realized P&L","Currency"
                "Trades","Data","MSFT","2024-11-15 10:30:00","INVALID","400.00","2000.00","-5.00","150.00","USD"
                """;

        assertThatThrownBy(() -> sut.parse(toStream(csv), "test.csv"))
                .isInstanceOf(CsvRowValidationException.class);
    }

    // T.PARSER6 — position row with unparseable numeric field must collect the error and throw
    // CsvRowValidationException, not propagate a raw NumberFormatException (Requirement 13)
    @Test
    void parse_positionRowWithUnparseableQuantity_throwsCsvRowValidationException() {
        var csv = """
                "Open Positions","Header","Symbol","Description","Asset Class","Currency","Quantity","Cost Basis","Mark Price","Position Value","FIFO Unrealized P&L","Report Date"
                "Open Positions","Data","AAPL","Apple Inc","STK","USD","INVALID","1500.00","170.00","1700.00","200.00","2024-12-01"
                "Trades","Header","Symbol","Date/Time","Quantity","T. Price","Proceeds","Comm/Fee","FIFO Realized P&L","Currency"
                "Trades","Data","MSFT","2024-11-15 10:30:00","5","400.00","2000.00","-5.00","150.00","USD"
                """;

        assertThatThrownBy(() -> sut.parse(toStream(csv), "test.csv"))
                .isInstanceOf(CsvRowValidationException.class);
    }

    // T.PARSER7 — trade row with unparseable T. Price must throw CsvRowValidationException,
    // not NumberFormatException (Requirement 13 error-collection contract)
    @Test
    void parse_tradeRowWithUnparseablePrice_throwsCsvRowValidationException() {
        var csv = """
                "Open Positions","Header","Symbol","Description","Asset Class","Currency","Quantity","Cost Basis","Mark Price","Position Value","FIFO Unrealized P&L","Report Date"
                "Open Positions","Data","AAPL","Apple Inc","STK","USD","10","1500.00","170.00","1700.00","200.00","2024-12-01"
                "Trades","Header","Symbol","Date/Time","Quantity","T. Price","Proceeds","Comm/Fee","FIFO Realized P&L","Currency"
                "Trades","Data","MSFT","2024-11-15 10:30:00","5","1.5.0","2000.00","-5.00","150.00","USD"
                """;

        assertThatThrownBy(() -> sut.parse(toStream(csv), "test.csv"))
                .isInstanceOf(CsvRowValidationException.class);
    }

    // T.PARSER8 — trade row with unparseable Proceeds must throw CsvRowValidationException
    @Test
    void parse_tradeRowWithUnparseableProceeds_throwsCsvRowValidationException() {
        var csv = """
                "Open Positions","Header","Symbol","Description","Asset Class","Currency","Quantity","Cost Basis","Mark Price","Position Value","FIFO Unrealized P&L","Report Date"
                "Open Positions","Data","AAPL","Apple Inc","STK","USD","10","1500.00","170.00","1700.00","200.00","2024-12-01"
                "Trades","Header","Symbol","Date/Time","Quantity","T. Price","Proceeds","Comm/Fee","FIFO Realized P&L","Currency"
                "Trades","Data","MSFT","2024-11-15 10:30:00","5","400.00","N/A","-5.00","150.00","USD"
                """;

        assertThatThrownBy(() -> sut.parse(toStream(csv), "test.csv"))
                .isInstanceOf(CsvRowValidationException.class);
    }

    // T.PARSER9 — trade row with unparseable Comm/Fee must throw CsvRowValidationException
    @Test
    void parse_tradeRowWithUnparseableCommFee_throwsCsvRowValidationException() {
        var csv = """
                "Open Positions","Header","Symbol","Description","Asset Class","Currency","Quantity","Cost Basis","Mark Price","Position Value","FIFO Unrealized P&L","Report Date"
                "Open Positions","Data","AAPL","Apple Inc","STK","USD","10","1500.00","170.00","1700.00","200.00","2024-12-01"
                "Trades","Header","Symbol","Date/Time","Quantity","T. Price","Proceeds","Comm/Fee","FIFO Realized P&L","Currency"
                "Trades","Data","MSFT","2024-11-15 10:30:00","5","400.00","2000.00","--fee","150.00","USD"
                """;

        assertThatThrownBy(() -> sut.parse(toStream(csv), "test.csv"))
                .isInstanceOf(CsvRowValidationException.class);
    }

    // T.PARSER10 — trade row with unparseable FIFO Realized P&L must throw CsvRowValidationException
    @Test
    void parse_tradeRowWithUnparseableFifoRealizedPnl_throwsCsvRowValidationException() {
        var csv = """
                "Open Positions","Header","Symbol","Description","Asset Class","Currency","Quantity","Cost Basis","Mark Price","Position Value","FIFO Unrealized P&L","Report Date"
                "Open Positions","Data","AAPL","Apple Inc","STK","USD","10","1500.00","170.00","1700.00","200.00","2024-12-01"
                "Trades","Header","Symbol","Date/Time","Quantity","T. Price","Proceeds","Comm/Fee","FIFO Realized P&L","Currency"
                "Trades","Data","MSFT","2024-11-15 10:30:00","5","400.00","2000.00","-5.00","pnl_bad","USD"
                """;

        assertThatThrownBy(() -> sut.parse(toStream(csv), "test.csv"))
                .isInstanceOf(CsvRowValidationException.class);
    }

    private InputStream toStream(String csv) {
        return new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8));
    }
}
