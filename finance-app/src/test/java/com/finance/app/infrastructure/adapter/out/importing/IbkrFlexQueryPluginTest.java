package com.finance.app.infrastructure.adapter.out.importing;

import com.finance.app.domain.model.IbkrSnapshot;
import com.finance.app.domain.model.importing.ImportDataType;
import com.finance.app.domain.model.importing.ParseResult;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

import static com.finance.app.testsupport.ImportDateFormatsFixture.dateFormats;
import static org.assertj.core.api.Assertions.assertThat;

class IbkrFlexQueryPluginTest {

    private static final String HEADER =
            "HEADER,POST,Symbol,Description,AssetClass,CurrencyPrimary,Quantity,CostBasisMoney,MarkPrice,PositionValue,FifoPnlUnrealized,ReportDate\n";

    private final IbkrFlexQueryPlugin sut = new IbkrFlexQueryPlugin(dateFormats());

    private static String sample() throws Exception {
        return Files.readString(Path.of("e2e/sample_data/OpenPositionsFlexMyFInAppv1_sanitised.csv"));
    }

    // T.FLEX1
    @Test
    void metadata_isPortfolioIbkrFlexQuery() {
        assertThat(sut.dataType()).isEqualTo(ImportDataType.PORTFOLIO);
        assertThat(sut.formatName()).isEqualTo("IBKR Flex Query");
    }

    // T.FLEX2
    @Test
    void detects_flexHeaderFirstLine_true() {
        assertThat(sut.detects(HEADER + "DATA,POST,A,B,STK,USD,1,1,1,1,1,04/12/2026\n")).isTrue();
    }

    // T.FLEX3
    @Test
    void detects_activityStatementContent_false() {
        assertThat(sut.detects("\"Open Positions\",\"Header\",\"Symbol\"\n")).isFalse();
    }

    // T.FLEX4
    @Test
    void detects_emptyContent_false() {
        assertThat(sut.detects("")).isFalse();
    }

    // T.FLEX5
    @Test
    void parse_sampleFile_18RowsAsOf20261204NoErrorsRateRowsSkipped() throws Exception {
        ParseResult r = sut.parse(sample());

        assertThat(r.errors()).isEmpty();
        assertThat(r.rows()).hasSize(18);
        assertThat(r.asOfDate()).isEqualTo(LocalDate.of(2026, 12, 4));
    }

    // T.FLEX6
    @Test
    void parse_firstRow_mappedToDomainColumns() throws Exception {
        var first = sut.parse(sample()).rows().get(0);

        assertThat(first.rowNumber()).isEqualTo(2);
        assertThat(first.values().keySet()).containsExactlyElementsOf(ImportDataType.PORTFOLIO.columns());
        assertThat(first.values()).containsEntry("Symbol", "TPW")
                .containsEntry("Description", "TEMPLE & WEBSTER GROUP LTD")
                .containsEntry("Asset Class", "STK")
                .containsEntry("Currency", "AUD")
                .containsEntry("Quantity", "10")
                .containsEntry("Cost Basis", "200")
                .containsEntry("Mark Price", "6.89")
                .containsEntry("Position Value", "300")
                .containsEntry("Unrealized P&L", "400");
    }

    // T.FLEX7
    @Test
    void parse_nonNumericQuantity_errorWithRowAndColumn() {
        var r = sut.parse(HEADER + "DATA,POST,A,Desc,STK,USD,abc,1,1,1,1,04/12/2026\n");

        assertThat(r.errors()).hasSize(1);
        assertThat(r.errors().get(0).rowNumber()).isEqualTo(2);
        assertThat(r.errors().get(0).column()).isEqualTo("Quantity");
        assertThat(r.errors().get(0).message()).contains("Not a number");
    }

    // T.FLEX8
    @Test
    void parse_emptySymbol_valueRequiredError() {
        var r = sut.parse(HEADER + "DATA,POST,,Desc,STK,USD,1,1,1,1,1,04/12/2026\n");

        assertThat(r.errors()).anySatisfy(e -> {
            assertThat(e.column()).isEqualTo("Symbol");
            assertThat(e.message()).isEqualTo("Value is required");
        });
    }

    // T.FLEX9
    @Test
    void parse_isoReportDate_accepted() {
        var r = sut.parse(HEADER + "DATA,POST,A,Desc,STK,USD,1,1,1,1,1,2026-12-04\n");

        assertThat(r.errors()).isEmpty();
        assertThat(r.asOfDate()).isEqualTo(LocalDate.of(2026, 12, 4));
    }

    // T.FLEX9b
    @Test
    void parse_unsupportedReportDate_dateErrorListsAcceptedFormats() {
        var r = sut.parse(HEADER + "DATA,POST,A,Desc,STK,USD,1,1,1,1,1,20261204\n");

        assertThat(r.errors()).anySatisfy(e -> {
            assertThat(e.column()).isEqualTo("Report Date");
            assertThat(e.message()).contains("Invalid date").contains("DD/MM/YYYY or YYYY-MM-DD");
        });
    }

    // T.FLEX10
    @Test
    void parse_headerWithoutMarkPrice_requiredColumnMissingOnRow1() {
        String content = "HEADER,POST,Symbol,Description,AssetClass,CurrencyPrimary,Quantity,CostBasisMoney,PositionValue,FifoPnlUnrealized,ReportDate\n"
                + "DATA,POST,A,Desc,STK,USD,1,1,1,1,04/12/2026\n";

        var r = sut.parse(content);

        assertThat(r.errors()).anySatisfy(e -> {
            assertThat(e.rowNumber()).isEqualTo(1);
            assertThat(e.column()).isEqualTo("Mark Price");
            assertThat(e.message()).isEqualTo("Required column missing");
        });
    }

    // T.FLEX11
    @Test
    void parse_errorsOnSeveralRows_allReported() {
        var r = sut.parse(HEADER
                + "DATA,POST,A,Desc,STK,USD,x,1,1,1,1,04/12/2026\n"
                + "DATA,POST,B,Desc,STK,USD,1,y,1,1,1,04/12/2026\n"
                + "DATA,POST,C,Desc,STK,USD,1,1,1,1,z,04/12/2026\n");

        assertThat(r.hasErrors()).isTrue();
        assertThat(r.errors()).extracting(e -> e.rowNumber()).contains(2, 3, 4);
    }

    // T.FLEX12
    @Test
    void map_sampleFile_snapshotWith18PositionsNoTrades() throws Exception {
        IbkrSnapshot snap = sut.map(sut.parse(sample()));

        assertThat(snap.reportDate()).isEqualTo(LocalDate.of(2026, 12, 4));
        assertThat(snap.positions()).hasSize(18);
        assertThat(snap.positions()).allSatisfy(h -> assertThat(h.platform()).isEqualTo("IBKR"));
        assertThat(snap.trades()).isEmpty();
        var p = snap.positions().get(0);
        assertThat(p.symbol()).isEqualTo("TPW");
        assertThat(p.quantity()).isEqualByComparingTo(new BigDecimal("10"));
        assertThat(p.markPrice()).isEqualByComparingTo(new BigDecimal("6.89"));
        assertThat(p.unrealisedPnl()).isEqualByComparingTo(new BigDecimal("400"));
    }
}
