package com.finance.app.infrastructure.adapter.out.importing;

import com.finance.app.domain.model.AccountType;
import com.finance.app.domain.model.importing.ImportDataType;
import com.finance.app.domain.model.importing.ImportError;
import com.finance.app.domain.model.importing.ParseResult;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class BankAccountsSheetPluginTest {

    private static final Clock CLOCK =
            Clock.fixed(LocalDate.of(2026, 12, 6).atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
    private static final String HEADER = "bank,acc_no,account_currency,amount_chf,as_of_date,";
    private static final String TYPED_HEADER = "bank,acc_no,accountType,account_currency,amount_chf,as_of_date";

    private final BankAccountsSheetPlugin sut = new BankAccountsSheetPlugin(CLOCK);

    private static String file(String... lines) { return String.join("\n", lines) + "\n"; }

    private static String sample() throws Exception {
        return Files.readString(Path.of("e2e/sample_data/sanitised_sample_accounts_raw.csv"))
                .replace("\r\n", "\n").replaceFirst("^﻿", "");
    }

    private static boolean hasError(ParseResult r, int line, String column, String text) {
        return r.errors().stream().anyMatch(e -> e.rowNumber() == line && e.column().equals(column)
                && e.message().contains(text));
    }

    // T.BAS1
    @Test
    void identity() {
        assertThat(sut.dataType()).isEqualTo(ImportDataType.valueOf("ACCOUNTS"));
        assertThat(sut.formatName()).isEqualTo("Bank accounts sheet");
    }

    // T.BAS2
    @Test
    void detects_sampleHeaderWithBomAndDifferentOrder_true() throws Exception {
        assertThat(sut.detects(sample())).isTrue();
        assertThat(sut.detects("﻿" + sample())).isTrue();
        assertThat(sut.detects("as_of_date,amount_chf,account_currency,acc_no,bank\nx")).isTrue();
    }

    // T.BAS3
    @Test
    void detects_otherFormats_false() {
        assertThat(sut.detects("bankName,accountNumber,accountType,balance,currency,asOfDate\nx")).isFalse();
        assertThat(sut.detects("Open Positions,Header,DataDiscriminator\nx")).isFalse();
        assertThat(sut.detects("Symbol,DateTime,Quantity,TradePrice,Proceeds,IBCommission,FifoPnlRealized,CurrencyPrimary,TradeID\nx")).isFalse();
    }

    // T.BAS4
    @Test
    void parse_sample_19RowsNoErrorsSummaryDropped() throws Exception {
        var r = sut.parse(sample());

        assertThat(r.errors()).isEmpty();
        assertThat(r.rows()).hasSize(19);
        assertThat(r.asOfDate()).isEqualTo(LocalDate.of(2026, 10, 10));
        assertThat(r.rows().get(0).rowNumber()).isEqualTo(2);
        assertThat(r.rows().get(18).rowNumber()).isEqualTo(20);
        var v = r.rows().get(0).values();
        assertThat(v).containsEntry("Account Number", "1037 201 1").containsEntry("Balance", "42545")
                .containsEntry("Currency", "CHF").containsEntry("Account Type", "SAVINGS")
                .containsEntry("Bank Name", "BANK_B").containsEntry("As Of Date", "2026-10-10");
    }

    // T.BAS5
    @Test
    void parse_accountTypeColumn_blankDefaultsSavings_validKept_invalidIsError() {
        var r = sut.parse(file(TYPED_HEADER,
                "B1,N1,,CHF,10,10-Oct-26",
                "B2,N2,CHECKING,CHF,20,10-Oct-26",
                "B3,N3,MORTGAGE,CHF,30,10-Oct-26"));

        assertThat(r.rows().get(0).values()).containsEntry("Account Type", "SAVINGS");
        assertThat(r.rows().get(1).values()).containsEntry("Account Type", "CHECKING");
        assertThat(hasError(r, 4, "Account Type", "MORTGAGE")).isTrue();
    }

    // T.BAS6
    @Test
    void parse_badBalance_error() {
        var r = sut.parse(file(HEADER, "B,N,CHF,12a,10-Oct-26,"));
        assertThat(hasError(r, 2, "Balance", "Not a number")).isTrue();
    }

    // T.BAS7
    @Test
    void parse_badDates_error_lowerCaseMonthAccepted() {
        var bad = sut.parse(file(HEADER, "B,N,CHF,1,2026-10-10,", "B,M,CHF,1,32-Oct-26,"));
        assertThat(hasError(bad, 2, "As Of Date", "Invalid date")).isTrue();
        assertThat(hasError(bad, 3, "As Of Date", "Invalid date")).isTrue();

        var ok = sut.parse(file(HEADER, "B,N,CHF,1,10-oct-26,"));
        assertThat(ok.errors()).isEmpty();
        assertThat(ok.asOfDate()).isEqualTo(LocalDate.of(2026, 10, 10));
    }

    // T.BAS8
    @Test
    void parse_twoDistinctDates_errorOnDifferingRow() {
        var r = sut.parse(file(HEADER, "B,N,CHF,1,10-Oct-26,", "B,M,CHF,1,11-Oct-26,"));
        assertThat(hasError(r, 3, "As Of Date", "More than one as-of date")).isTrue();
    }

    // T.BAS9
    @Test
    void parse_futureDate_error() {
        var r = sut.parse(file(HEADER, "B,N,CHF,1,07-Dec-26,"));
        assertThat(hasError(r, 2, "As Of Date", "Date must not be in the future")).isTrue();
    }

    // T.BAS10
    @Test
    void parse_missingRequiredValues_error() {
        var r = sut.parse(file(HEADER, ",N,CHF,1,10-Oct-26,", "B,,CHF,1,10-Oct-26,"));
        // first cell blank => summary row, dropped; second row has blank acc_no
        assertThat(hasError(r, 3, "Account Number", "Value is required")).isTrue();
        var r2 = sut.parse(file("bank,acc_no,account_currency,amount_chf,as_of_date", "B,N,,1,10-Oct-26", "B,N2,CHF,,10-Oct-26"));
        assertThat(hasError(r2, 2, "Currency", "Value is required")).isTrue();
        assertThat(hasError(r2, 3, "Balance", "Value is required")).isTrue();
    }

    // T.BAS11
    @Test
    void parse_headerOnlyOrSummaryOnly_noAccountsFound() {
        for (String content : new String[]{file(HEADER), file(HEADER, ",,total,5,,", ",,,,,")}) {
            var r = sut.parse(content);
            assertThat(r.errors()).containsExactly(new ImportError(1, "File", "No accounts found"));
        }
    }

    // T.BAS12
    @Test
    void parse_reportsAllErrorsAtOnce() {
        var r = sut.parse(file(HEADER, "B,N,CHF,x,10-Oct-26,", "B,M,CHF,1,bad,", ",,,,,", "B,,CHF,1,10-Oct-26,"));
        assertThat(r.errors()).hasSize(3);
    }

    // T.BAS13
    @Test
    void map_producesAnonymiseTrueRealNumbersAndAsOfDate() throws Exception {
        var imp = sut.map(sut.parse(sample()));

        assertThat(imp.anonymise()).isTrue();
        assertThat(imp.asOfDate()).isEqualTo(LocalDate.of(2026, 10, 10));
        assertThat(imp.accounts()).hasSize(19);
        var first = imp.accounts().get(0);
        assertThat(first.accountNumber()).isEqualTo("1037 201 1");
        assertThat(first.accountType()).isEqualTo(AccountType.SAVINGS);
        assertThat(first.balance()).isEqualByComparingTo(new BigDecimal("42545"));
        assertThat(imp.accounts()).allSatisfy(a -> assertThat(a.asOfDate()).isEqualTo(LocalDate.of(2026, 10, 10)));
    }
}
