package com.finance.app.infrastructure.adapter.out.importing;

import com.finance.app.domain.model.importing.ImportDataType;
import com.finance.app.domain.model.importing.ImportError;
import com.finance.app.domain.model.importing.ParseResult;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class FinanceAppAccountsCsvPluginTest {

    private static final Clock CLOCK =
            Clock.fixed(LocalDate.of(2026, 12, 6).atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
    private static final String HEADER = "bankName,accountNumber,accountType,balance,currency,asOfDate";

    private final FinanceAppAccountsCsvPlugin sut = new FinanceAppAccountsCsvPlugin(CLOCK);

    private static String file(String... lines) { return String.join("\n", lines) + "\n"; }

    private static boolean hasError(ParseResult r, int line, String column) {
        return r.errors().stream().anyMatch(e -> e.rowNumber() == line && e.column().equals(column));
    }

    // T.FAC1
    @Test
    void identity() {
        assertThat(sut.dataType()).isEqualTo(ImportDataType.valueOf("ACCOUNTS"));
        assertThat(sut.formatName()).isEqualTo("Finance App accounts CSV");
    }

    // T.FAC2
    @Test
    void detects_exactHeaderAndExtraTrailingColumn_true() {
        assertThat(sut.detects(HEADER + "\nx")).isTrue();
        assertThat(sut.detects(HEADER + ",extra\nx")).isTrue();
    }

    // T.FAC3
    @Test
    void detects_wrongOrderTypoMissingOrRawHeader_false() {
        assertThat(sut.detects("accountNumber,bankName,accountType,balance,currency,asOfDate\nx")).isFalse();
        assertThat(sut.detects("bankName,acctNumber,accountType,balance,currency,asOfDate\nx")).isFalse();
        assertThat(sut.detects("bankName,accountNumber,accountType,balance,currency\nx")).isFalse();
        assertThat(sut.detects("bank,acc_no,account_currency,amount_chf,as_of_date\nx")).isFalse();
    }

    // T.FAC4
    @Test
    void parse_valid_rowsAsGiven() {
        var r = sut.parse(file(HEADER,
                "ING,NL91,CHECKING,500.50,EUR,2026-09-30",
                "UBS,CH93,SAVINGS,10,CHF,2026-09-30",
                "ZKB,CH11,CREDIT,-5,CHF,2026-09-30"));

        assertThat(r.errors()).isEmpty();
        assertThat(r.rows()).hasSize(3);
        assertThat(r.asOfDate()).isEqualTo(LocalDate.of(2026, 9, 30));
        assertThat(r.rows().get(0).rowNumber()).isEqualTo(2);
        assertThat(r.rows().get(0).values()).containsEntry("Bank Name", "ING")
                .containsEntry("Account Number", "NL91").containsEntry("Account Type", "CHECKING")
                .containsEntry("Balance", "500.50").containsEntry("Currency", "EUR")
                .containsEntry("As Of Date", "2026-09-30");
    }

    // T.FAC5
    @Test
    void parse_validatorErrors_mappedToLineAndDomainColumn() {
        var r = sut.parse(file(HEADER,
                "ING,N1,CHECKING,abc,EUR,2026-09-30",
                "ING,N2,MORTGAGE,1,EUR,2026-09-30",
                ",N3,SAVINGS,1,EUR,2026-09-30",
                "ING,N4,SAVINGS,1,EUR,30.09.2026",
                "ING,N5,SAVINGS,1,EUR,2026-12-07"));

        assertThat(hasError(r, 2, "Balance")).isTrue();
        assertThat(hasError(r, 3, "Account Type")).isTrue();
        assertThat(hasError(r, 4, "Bank Name")).isTrue();
        assertThat(hasError(r, 5, "As Of Date")).isTrue();
        assertThat(hasError(r, 6, "As Of Date")).isTrue();
        assertThat(r.errors()).hasSize(5);
    }

    // T.FAC6
    @Test
    void parse_twoDistinctDates_error() {
        var r = sut.parse(file(HEADER, "ING,N1,SAVINGS,1,EUR,2026-09-30", "ING,N2,SAVINGS,1,EUR,2026-09-29"));
        assertThat(hasError(r, 3, "As Of Date")).isTrue();
    }

    // T.FAC7
    @Test
    void parse_headerOnly_noAccountsFound() {
        assertThat(sut.parse(file(HEADER)).errors())
                .containsExactly(new ImportError(1, "File", "No accounts found"));
    }

    // T.FAC8
    @Test
    void map_anonymiseFalse_numbersUnchanged() {
        var imp = sut.map(sut.parse(file(HEADER, "ING,NL91,CHECKING,500.50,EUR,2026-09-30")));

        assertThat(imp.anonymise()).isFalse();
        assertThat(imp.asOfDate()).isEqualTo(LocalDate.of(2026, 9, 30));
        assertThat(imp.accounts()).hasSize(1);
        assertThat(imp.accounts().get(0).accountNumber()).isEqualTo("NL91");
    }
}
