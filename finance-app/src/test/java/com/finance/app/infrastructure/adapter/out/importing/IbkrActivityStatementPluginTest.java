package com.finance.app.infrastructure.adapter.out.importing;

import com.finance.app.domain.model.IbkrSnapshot;
import com.finance.app.domain.model.importing.ImportDataType;
import com.finance.app.domain.model.importing.ParseResult;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class IbkrActivityStatementPluginTest {

    private static final String HDR = "\"Open Positions\",\"Header\",\"Symbol\",\"Description\",\"Asset Class\",\"Currency\",\"Quantity\",\"Cost Basis\",\"Mark Price\",\"Position Value\",\"FIFO Unrealized P&L\",\"Report Date\"\n";

    private final IbkrActivityStatementPlugin sut = new IbkrActivityStatementPlugin();

    private static String read(String name) throws Exception {
        return Files.readString(Path.of("e2e/data/" + name));
    }

    // T.ACT1
    @Test
    void metadata_isPortfolioIbkrActivityStatement() {
        assertThat(sut.dataType()).isEqualTo(ImportDataType.PORTFOLIO);
        assertThat(sut.formatName()).isEqualTo("IBKR Activity Statement");
    }

    // T.ACT2
    @Test
    void detects_openPositionsHeaderFirstLine_true() {
        assertThat(sut.detects("\"Open Positions\",\"Header\",\"Symbol\"\n")).isTrue();
    }

    // T.ACT3
    @Test
    void detects_flexContent_false() {
        assertThat(sut.detects("HEADER,POST,Symbol\n")).isFalse();
    }

    // T.ACT4
    @Test
    void parse_validFixture_5RowsAsOf20261130NoErrors() throws Exception {
        ParseResult r = sut.parse(read("portfolio_ibkr_valid_2026-11-30.csv"));

        assertThat(r.errors()).isEmpty();
        assertThat(r.rows()).hasSize(5);
        assertThat(r.asOfDate()).isEqualTo(LocalDate.of(2026, 11, 30));
        assertThat(r.rows().get(0).values()).containsEntry("Symbol", "AAPL")
                .containsEntry("Unrealized P&L", "100.00");
    }

    // T.ACT5
    @Test
    void map_validFixture_5PositionsAnd4Trades() throws Exception {
        IbkrSnapshot snap = sut.map(sut.parse(read("portfolio_ibkr_valid_2026-11-30.csv")));

        assertThat(snap.reportDate()).isEqualTo(LocalDate.of(2026, 11, 30));
        assertThat(snap.positions()).hasSize(5);
        assertThat(snap.positions()).allSatisfy(h -> assertThat(h.platform()).isEqualTo("IBKR"));
        assertThat(snap.trades()).hasSize(4);
    }

    // T.ACT6
    @Test
    void parse_badNumberFixture_quantityErrorOnRow2() throws Exception {
        ParseResult r = sut.parse(read("portfolio_ibkr_invalid_bad_number.csv"));

        assertThat(r.errors()).anySatisfy(e -> {
            assertThat(e.rowNumber()).isEqualTo(2);
            assertThat(e.column()).isEqualTo("Quantity");
            assertThat(e.message()).contains("Not a number");
        });
    }

    // T.ACT7
    @Test
    void parse_missingColumnFixture_unrealizedPnlRequiredColumnMissing() throws Exception {
        ParseResult r = sut.parse(read("portfolio_ibkr_invalid_missing_column.csv"));

        assertThat(r.errors()).anySatisfy(e -> {
            assertThat(e.rowNumber()).isEqualTo(1);
            assertThat(e.column()).isEqualTo("Unrealized P&L");
            assertThat(e.message()).isEqualTo("Required column missing");
        });
    }

    // T.ACT8
    @Test
    void parse_noTradesSection_isValidWithNoTrades() {
        String content = HDR
                + "\"Open Positions\",\"Data\",\"AAPL\",\"Apple Inc\",\"STK\",\"USD\",\"10\",\"1400.00\",\"150.00\",\"1500.00\",\"100.00\",\"2026-11-30\"\n";

        ParseResult r = sut.parse(content);

        assertThat(r.errors()).isEmpty();
        assertThat(sut.map(r).trades()).isEmpty();
    }

    // T.ACT9
    @Test
    void parse_flexStyleDate_dateErrorMentionsIsoFormat() {
        String content = HDR
                + "\"Open Positions\",\"Data\",\"AAPL\",\"Apple Inc\",\"STK\",\"USD\",\"10\",\"1400.00\",\"150.00\",\"1500.00\",\"100.00\",\"30/11/2026\"\n";

        assertThat(sut.parse(content).errors()).anySatisfy(e -> {
            assertThat(e.column()).isEqualTo("Report Date");
            assertThat(e.message()).contains("YYYY-MM-DD");
        });
    }
}
