package com.finance.app.infrastructure.adapter.out.importing;

import com.finance.app.domain.model.IbkrTrade;
import com.finance.app.domain.model.importing.ImportError;
import com.finance.app.domain.model.importing.ParseResult;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static com.finance.app.testsupport.ImportDateFormatsFixture.dateFormats;
import static com.finance.app.testsupport.TradeTestSupport.*;
import static org.assertj.core.api.Assertions.assertThat;

class IbkrFlexTradesPluginTest {

    private static final String HEADER =
            "Symbol,DateTime,Quantity,TradePrice,Proceeds,IBCommission,FifoPnlRealized,CurrencyPrimary,TradeID";
    private static final String FX_HEADER = "Date/Time,FromCurrency,ToCurrency,Rate,,,,,";

    private final IbkrFlexTradesPlugin sut = new IbkrFlexTradesPlugin(dateFormats());

    private static String file(String... lines) { return String.join("\n", lines) + "\n"; }

    private static String valid3() {
        return file(HEADER,
                "AAPL,09/08/2026 19:59,10,150.5,-1505,-1.2,0,USD,T1",
                "MSFT,10/08/2026 10:00,-5,400,2000,-1,25.5,USD,T2",
                "NESN,04/12/2026 08:15,3,100,-300,-0.5,0,CHF,T3",
                FX_HEADER,
                "01/01/2026 00:00,USD,CHF,0.9,,,,,",
                "02/01/2026 00:00,USD,CHF,0.91,,,,,");
    }

    private static List<String> columns(List<ImportError> errors) {
        return errors.stream().map(ImportError::column).toList();
    }

    // T.FTP1
    @Test
    void identity_isTradesIbkrFlexQueryTrades() {
        assertThat(sut.dataType()).isEqualTo(trades());
        assertThat(sut.formatName()).isEqualTo("IBKR Flex Query Trades");
    }

    // T.FTP2
    @Test
    void detects_exactHeader_true_withBomAndCrlf() {
        assertThat(sut.detects(HEADER + "\nrow")).isTrue();
        assertThat(sut.detects("﻿" + HEADER + "\nrow")).isTrue();
        assertThat(sut.detects(HEADER + "\r\nrow")).isTrue();
    }

    // T.FTP3
    @Test
    void detects_otherContent_false() {
        assertThat(sut.detects("HEADER,POST,Symbol\nDATA,POST,AAPL")).isFalse();
        assertThat(sut.detects("Open Positions,Header,DataDiscriminator\n")).isFalse();
        assertThat(sut.detects(HEADER + ",Extra\nrow")).isFalse();
        assertThat(sut.detects("Symbol,DateTime,Quantity,TradePrice,Proceeds,IBCommission,FifoPnlRealized,TradeID,CurrencyPrimary\n"))
                .isFalse();
        assertThat(sut.detects("")).isFalse();
    }

    // T.FTP4
    @Test
    void parse_validFileWithFxSection_threeRowsRangeAndAsOf_noErrors() {
        ParseResult r = sut.parse(valid3());

        assertThat(r.errors()).isEmpty();
        assertThat(r.rows()).hasSize(3);
        assertThat(r.asOfDate()).isEqualTo(LocalDate.of(2026, 12, 4));
        Object range = dateRange(r);
        assertThat(rangeFrom(range)).isEqualTo(LocalDate.of(2026, 8, 9));
        assertThat(rangeTo(range)).isEqualTo(LocalDate.of(2026, 12, 4));
        assertThat(r.rows().get(0).rowNumber()).isEqualTo(2);
        assertThat(r.rows().get(0).values())
                .containsEntry("Symbol", "AAPL")
                .containsEntry("Date/Time", "2026-08-09 19:59")
                .containsEntry("Trade ID", "T1");
        assertThat(r.rows().get(0).values().keySet()).containsExactlyElementsOf(trades().columns());
    }

    // T.FTP5
    @Test
    void parse_noTrailingFxSection_stillParses() {
        ParseResult r = sut.parse(file(HEADER, "AAPL,09/08/2026 19:59,10,150.5,-1505,-1.2,0,USD,T1"));
        assertThat(r.errors()).isEmpty();
        assertThat(r.rows()).hasSize(1);
    }

    // T.FTP6
    @Test
    void map_keepsPrecisionNegativesOrderAndTradeId() {
        ParseResult r = sut.parse(file(HEADER,
                "AAPL,09/08/2026 19:59,-10.50,150.123456789,-16.329664,-1.2,0.000001,USD,T1",
                "MSFT,10/08/2026 10:00,5,400,2000,-1,25.5,USD,T2"));

        List<IbkrTrade> trades = sut.map(r);

        assertThat(trades).hasSize(2);
        IbkrTrade t = trades.get(0);
        assertThat(t.symbol()).isEqualTo("AAPL");
        assertThat(t.dateTime()).isEqualTo(LocalDateTime.of(2026, 8, 9, 19, 59));
        assertThat(t.quantity()).isEqualByComparingTo(new BigDecimal("-10.50"));
        assertThat(t.tradePrice().toPlainString()).isEqualTo("150.123456789");
        assertThat(t.proceeds().toPlainString()).isEqualTo("-16.329664");
        assertThat(t.commission().toPlainString()).isEqualTo("-1.2");
        assertThat(t.realisedPnl().toPlainString()).isEqualTo("0.000001");
        assertThat(t.currency()).isEqualTo("USD");
        assertThat(tradeId(t)).isEqualTo("T1");
        assertThat(trades.get(1).symbol()).isEqualTo("MSFT");
        assertThat(tradeId(trades.get(1))).isEqualTo("T2");
    }

    // T.FTP7
    @Test
    void parse_badNumberInProceeds_errorWithLineAndColumn_extraNull() {
        ParseResult r = sut.parse(file(HEADER,
                "AAPL,09/08/2026 19:59,10,150.5,-1505,-1.2,0,USD,T1",
                "MSFT,10/08/2026 10:00,5,400,abc,-1,25.5,USD,T2"));

        assertThat(r.errors()).hasSize(1);
        ImportError e = r.errors().get(0);
        assertThat(e.rowNumber()).isEqualTo(3);
        assertThat(e.column()).isEqualTo("Proceeds");
        assertThat(e.message()).contains("Not a number").contains("abc");
        assertThat(r.extra()).isNull();
    }

    // T.FTP8
    @Test
    void parse_badDateTime_errorsOnDateTimeColumn() {
        ParseResult r = sut.parse(file(HEADER,
                "AAPL,31/02/2026 10:00,10,150.5,-1505,-1.2,0,USD,T1",
                "MSFT,2026/01/05 10:00,5,400,2000,-1,25.5,USD,T2"));

        assertThat(r.errors()).extracting(ImportError::rowNumber).containsExactly(2, 3);
        assertThat(columns(r.errors())).containsOnly("Date/Time");
        assertThat(r.errors().get(0).message()).contains("Invalid date/time").contains("DD/MM/YYYY HH:mm");
    }

    // T.FTP8b
    @Test
    void parse_isoDateTime_accepted() {
        ParseResult r = sut.parse(file(HEADER,
                "AAPL,2026-01-05 10:00,10,150.5,-1505,-1.2,0,USD,T1",
                "MSFT,2026-01-06 11:30:15,5,400,2000,-1,25.5,USD,T2"));

        assertThat(r.errors()).isEmpty();
        assertThat(sut.map(r)).extracting(IbkrTrade::dateTime).containsExactly(
                LocalDateTime.of(2026, 1, 5, 10, 0), LocalDateTime.of(2026, 1, 6, 11, 30, 15));
    }

    // T.FTP9
    @Test
    void parse_emptySymbol_requiredError() {
        ParseResult r = sut.parse(file(HEADER, ",09/08/2026 19:59,10,150.5,-1505,-1.2,0,USD,T1"));

        assertThat(r.errors()).hasSize(1);
        assertThat(r.errors().get(0).rowNumber()).isEqualTo(2);
        assertThat(r.errors().get(0).column()).isEqualTo("Symbol");
        assertThat(r.errors().get(0).message()).isEqualTo("Value is required");
    }

    // T.FTP10
    @Test
    void parse_shortRow_requiredErrorForEachMissingColumn() {
        ParseResult r = sut.parse(file(HEADER, "AAPL,09/08/2026 19:59,10,150.5,-1505,-1.2"));

        assertThat(columns(r.errors())).containsExactly("Realised P&L", "Currency", "Trade ID");
        assertThat(r.errors()).allSatisfy(e -> {
            assertThat(e.rowNumber()).isEqualTo(2);
            assertThat(e.message()).isEqualTo("Value is required");
        });
    }

    // T.FTP11
    @Test
    void parse_severalBadRows_allErrorsReportedAtOnce() {
        ParseResult r = sut.parse(file(HEADER,
                "AAPL,09/08/2026 19:59,xx,150.5,-1505,-1.2,0,USD,T1",
                "MSFT,99/99/2026 10:00,5,400,2000,-1,25.5,USD,T2",
                ",10/08/2026 10:00,5,400,2000,-1,25.5,USD,T3"));

        assertThat(r.errors()).extracting(ImportError::rowNumber, ImportError::column)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(2, "Quantity"),
                        org.assertj.core.groups.Tuple.tuple(3, "Date/Time"),
                        org.assertj.core.groups.Tuple.tuple(4, "Symbol"));
        assertThat(r.extra()).isNull();
    }

    // T.FTP12
    @Test
    void parse_headerOnly_noTradesFoundError() {
        ParseResult r = sut.parse(file(HEADER));

        assertThat(r.errors()).hasSize(1);
        assertThat(r.errors().get(0).message()).isEqualTo("No trades found");
        assertThat(r.errors().get(0).column()).isEqualTo("File");
        assertThat(r.errors().get(0).rowNumber()).isEqualTo(1);
        assertThat(r.asOfDate()).isNull();
        assertThat(dateRange(r)).isNull();
    }

    // T.FTP13
    @Test
    void parse_headerThenFxSection_noTradesFoundError() {
        ParseResult r = sut.parse(file(HEADER, FX_HEADER, "01/01/2026 00:00,USD,CHF,0.9,,,,,"));

        assertThat(r.errors()).extracting(ImportError::message).containsExactly("No trades found");
        assertThat(r.rows()).isEmpty();
    }

    // T.FTP14
    @Test
    void parse_blankLinesBetweenTrades_skippedAndLineNumbersMatchFile() {
        ParseResult r = sut.parse(file(HEADER,
                "AAPL,09/08/2026 19:59,10,150.5,-1505,-1.2,0,USD,T1",
                "",
                "MSFT,10/08/2026 10:00,5,400,abc,-1,25.5,USD,T2"));

        assertThat(r.rows()).hasSize(2);
        assertThat(r.rows().get(1).rowNumber()).isEqualTo(4);
        assertThat(r.errors()).hasSize(1);
        assertThat(r.errors().get(0).rowNumber()).isEqualTo(4);
    }

    // T.FTP15
    @Test
    void parse_emptyTradeId_requiredError() {
        ParseResult r = sut.parse(file(HEADER, "AAPL,09/08/2026 19:59,10,150.5,-1505,-1.2,0,USD,"));

        assertThat(r.errors()).hasSize(1);
        assertThat(r.errors().get(0).column()).isEqualTo("Trade ID");
        assertThat(r.errors().get(0).message()).isEqualTo("Value is required");
    }

    // T.FTP16
    @Test
    void parse_duplicateTradeId_errorOnLaterRow() {
        ParseResult r = sut.parse(file(HEADER,
                "AAPL,09/08/2026 19:59,10,150.5,-1505,-1.2,0,USD,T1",
                "MSFT,10/08/2026 10:00,5,400,2000,-1,25.5,USD,T1"));

        assertThat(r.errors()).hasSize(1);
        ImportError e = r.errors().get(0);
        assertThat(e.rowNumber()).isEqualTo(3);
        assertThat(e.column()).isEqualTo("Trade ID");
        assertThat(e.message()).contains("Duplicate Trade ID 'T1'").contains("row 2");
    }

    // T.FTP17
    @Test
    void parse_noErrors_extraHoldsTradesUsedByMap() {
        ParseResult r = sut.parse(valid3());

        assertThat(r.extra()).isInstanceOf(List.class);
        assertThat(sut.map(r)).hasSize(3);
        assertThat(sut.map(r)).isSameAs(r.extra());
    }

    // T.FTP18
    @Test
    void parse_fullSampleExport_readsAllTrades() throws IOException {
        String sample = Files.readString(Path.of("e2e/sample_data/sanitised_sample_TradesFlexMyFInAppv1.csv"));

        ParseResult r = sut.parse(sample);

        assertThat(r.errors()).isEmpty();
        assertThat(r.rows()).hasSize(639);
        assertThat(r.asOfDate()).isEqualTo(LocalDate.of(2026, 12, 4));
    }
}
