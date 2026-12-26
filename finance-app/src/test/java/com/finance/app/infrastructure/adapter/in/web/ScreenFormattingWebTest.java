package com.finance.app.infrastructure.adapter.in.web;

import com.finance.app.domain.model.AccountSortCriteria;
import com.finance.app.domain.model.AccountType;
import com.finance.app.domain.model.BankAccount;
import com.finance.app.domain.model.PortfolioView;
import com.finance.app.domain.port.in.GetPortfolioUseCase;
import com.finance.app.domain.model.ImportRecord;
import com.finance.app.domain.port.in.GetAccountImportsUseCase;
import com.finance.app.domain.port.in.SnapshotAwareGetAllAccountsUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.util.HtmlUtils;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * #31: screen formatting rules (ADR-0007), asserted on the rendered pages.
 * Number columns carry the right-align CSS class {@code num} on header and cells.
 */
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser
class ScreenFormattingWebTest {

    private static final String RIGHT = "num";

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void configureStorageFiles(DynamicPropertyRegistry registry) {
        registry.add("finance.storage.users-file", () -> tempDir.resolve("users.csv").toString());
        registry.add("finance.storage.accounts-file", () -> tempDir.resolve("accounts.csv").toString());
    }

    @Autowired MockMvc mockMvc;

    @MockBean GetPortfolioUseCase getPortfolioUseCase;
    @MockBean SnapshotAwareGetAllAccountsUseCase getAllAccountsUseCase;
    @MockBean GetAccountImportsUseCase getAccountImportsUseCase;

    @BeforeEach
    void setUp() {
        var date = LocalDate.of(2026, 12, 5);
        given(getAccountImportsUseCase.getAccountImports()).willReturn(List.of(
                new ImportRecord("2026-12-05_20261206T093000000", date, LocalDateTime.of(2026, 12, 6, 9, 30))));
        given(getAllAccountsUseCase.getAllAccountsForImport(any(AccountSortCriteria.class), any())).willReturn(List.of(
                BankAccount.create("Alpha", "111", AccountType.SAVINGS, dec("12345.6"), "chf", date),
                BankAccount.create("Beta", "222", AccountType.CHECKING, dec("-1234.5"), "USD", date)));

        given(getPortfolioUseCase.getPortfolio(any())).willReturn(new PortfolioView(
                List.of(new PortfolioView.AccountRow("Alpha", "111", "SAVINGS", date,
                        dec("12345.6"), "usd", dec("10878.943"), false)),
                List.of(new PortfolioView.HoldingRow("IBKR", "AAPL", "Apple Inc", "STK", "usd",
                        dec("1234.5000"), dec("1500"), dec("170.5"), dec("1234567"), dec("-1234.5"),
                        dec("-123.4"), date, dec("0.8812"), false, null)),
                List.of(new PortfolioView.RealisedPnlRow("MSFT", LocalDateTime.of(2026, 12, 5, 14, 30, 45),
                        dec("-5"), dec("1150"), dec("5750.000"), dec("-3"), dec("0"),
                        dec("1000.456"), "eur", BigDecimal.ONE, false, null)),
                dec("10878.943"), dec("-1234567.8"), dec("1000.456"), dec("9999999.999")));
    }

    // T.FMT1
    @Test
    void accountsTable_formatsAmountsDatesAndCurrencies() throws Exception {
        Table accounts = table(render("/accounts"), "accounts-table");

        assertThat(accounts.column("Balance")).containsExactly("12'345.60", "-1'234.50");
        assertThat(accounts.column("Currency")).containsExactly("CHF", "USD");
        assertThat(accounts.column("As Of Date")).containsExactly("05.12.2026", "05.12.2026");
    }

    // T.FMT2
    @Test
    void accountsTable_totalRowIsFormattedAndRightAligned() throws Exception {
        Cell total = cellWithTestId(render("/accounts"), "accounts-total-balance");

        assertThat(total.text()).isEqualTo("11'111.10");
        assertThat(total.classes()).contains(RIGHT);
    }

    // T.FMT3
    @Test
    void portfolioAccountsTable_formatsCells() throws Exception {
        Table accounts = table(render("/portfolio"), "portfolio-accounts-table");

        assertThat(accounts.column("As-of Date")).containsExactly("05.12.2026");
        assertThat(accounts.column("Balance")).containsExactly("12'345.60");
        assertThat(accounts.column("Currency")).containsExactly("USD");
        assertThat(accounts.column("Balance (CHF)")).containsExactly("10'878.94");
    }

    // T.FMT4
    @Test
    void holdingsTable_formatsCells() throws Exception {
        Table holdings = table(render("/portfolio"), "portfolio-holdings-table");

        assertThat(holdings.column("Currency")).containsExactly("USD");
        assertThat(holdings.column("FX Rate")).containsExactly("0.8812");
        assertThat(holdings.column("Quantity")).containsExactly("1234.5000");
        assertThat(holdings.column("Cost Basis")).containsExactly("1'500.00");
        assertThat(holdings.column("Mark Price")).containsExactly("170.50");
        assertThat(holdings.column("Position Value")).containsExactly("1'234'567.00");
        assertThat(holdings.column("Unrealised PnL")).containsExactly("-1'234.50");
        assertThat(holdings.column("Unrealised PnL (CHF)")).containsExactly("-123.40");
        assertThat(holdings.column("Report Date")).containsExactly("05.12.2026");
    }

    // T.FMT5
    @Test
    void pnlTable_formatsCells() throws Exception {
        Table pnl = table(render("/portfolio"), "portfolio-pnl-table");

        assertThat(pnl.column("Date/Time")).containsExactly("05.12.2026 14:30");
        assertThat(pnl.column("Quantity")).containsExactly("-5");
        assertThat(pnl.column("Trade Price")).containsExactly("1'150.00");
        assertThat(pnl.column("Proceeds")).containsExactly("5'750.00");
        assertThat(pnl.column("Commission")).containsExactly("-3.00");
        assertThat(pnl.column("Realised PnL")).containsExactly("0.00");
        assertThat(pnl.column("Realised PnL (CHF)")).containsExactly("1'000.46");
        assertThat(pnl.column("Currency")).containsExactly("EUR");
        assertThat(pnl.column("FX Rate")).containsExactly("1.0000");
    }

    // T.FMT6
    @Test
    void portfolioSubtotalsAndGrandTotal_areFormattedAndRightAligned() throws Exception {
        String html = render("/portfolio");

        assertTotal(html, "portfolio-accounts-subtotal", "10'878.94");
        assertTotal(html, "portfolio-holdings-subtotal", "-1'234'567.80");
        assertTotal(html, "portfolio-pnl-subtotal", "1'000.46");
        assertTotal(html, "portfolio-grand-total", "10'000'000.00");
    }

    // T.ALN1
    @Test
    void accountsTable_onlyNumberColumnsAreRightAligned() throws Exception {
        assertRightAligned(table(render("/accounts"), "accounts-table"), "Balance");
    }

    // T.ALN2
    @Test
    void portfolioAccountsTable_onlyNumberColumnsAreRightAligned() throws Exception {
        assertRightAligned(table(render("/portfolio"), "portfolio-accounts-table"),
                "Balance", "Balance (CHF)");
    }

    // T.ALN3
    @Test
    void holdingsTable_onlyNumberColumnsAreRightAligned() throws Exception {
        assertRightAligned(table(render("/portfolio"), "portfolio-holdings-table"),
                "FX Rate", "Quantity", "Cost Basis", "Mark Price", "Position Value", "Position Value (CHF)",
                "Unrealised PnL", "Unrealised PnL (CHF)");
    }

    // T.ALN4
    @Test
    void pnlTable_onlyNumberColumnsAreRightAligned() throws Exception {
        assertRightAligned(table(render("/portfolio"), "portfolio-pnl-table"),
                "Quantity", "Trade Price", "Proceeds", "Commission", "Realised PnL",
                "Realised PnL (CHF)", "FX Rate");
    }

    // T.ALN5
    @Test
    void stylesheet_rightAlignsNumberClass() throws Exception {
        String css = new ClassPathResource("static/css/style.css").getContentAsString(StandardCharsets.UTF_8);

        assertThat(css).containsPattern("\\." + RIGHT + "(?![\\w-])[^{}]*\\{[^}]*text-align:\\s*right");
    }

    // T.HDR1
    @ParameterizedTest
    @ValueSource(strings = {"/dashboard", "/accounts", "/portfolio", "/import"})
    void everyPage_hasExactlyOnePageTitle(String url) throws Exception {
        List<String> headings = matches(render(url), "<h1\\b([^>]*)>");

        assertThat(headings).hasSize(1);
        assertThat(classes(headings.get(0))).contains("page-title");
    }

    private static void assertRightAligned(Table table, String... numberColumns) {
        List<String> expected = Arrays.asList(numberColumns);
        assertThat(table.headers().stream().map(Cell::text)).containsAll(expected);
        for (int i = 0; i < table.headers().size(); i++) {
            String header = table.headers().get(i).text();
            boolean right = expected.contains(header);
            assertThat(table.headers().get(i).classes().contains(RIGHT))
                    .as("header '%s' right-aligned", header).isEqualTo(right);
            for (List<Cell> row : table.rows()) {
                assertThat(row.get(i).classes().contains(RIGHT))
                        .as("cell of '%s' right-aligned", header).isEqualTo(right);
            }
        }
    }

    /** The total amount is the last non-empty cell of the row with this test id. */
    private static void assertTotal(String html, String testId, String expected) {
        String row = first(html, "<tr\\b[^>]*data-testid=\"" + testId + "\"[^>]*>(.*?)</tr>");
        List<Cell> cells = cells(row, "td").stream().filter(c -> !c.text().isEmpty()).toList();
        Cell total = cells.get(cells.size() - 1);

        assertThat(total.text()).as(testId).isEqualTo(expected);
        assertThat(total.classes()).as(testId).contains(RIGHT);
    }

    private static Cell cellWithTestId(String html, String testId) {
        return cells(html, "td").stream()
                .filter(c -> c.attributes().contains("data-testid=\"" + testId + "\""))
                .findFirst().orElseThrow(() -> new AssertionError("no cell " + testId));
    }

    private static BigDecimal dec(String value) {
        return new BigDecimal(value);
    }

    private String render(String url) throws Exception {
        return mockMvc.perform(get(url))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private record Cell(String attributes, String text) {
        List<String> classes() {
            return ScreenFormattingWebTest.classes(attributes);
        }
    }

    /** Header cells and body rows of one rendered table. */
    private record Table(List<Cell> headers, List<List<Cell>> rows) {
        List<String> column(String header) {
            List<String> names = headers.stream().map(Cell::text).toList();
            int index = names.indexOf(header);
            assertThat(index).as("column '%s' in %s", header, names).isNotNegative();
            return rows.stream().map(row -> row.get(index).text()).toList();
        }
    }

    private static Table table(String html, String testId) {
        String table = first(html, "<table[^>]*data-testid=\"" + testId + "\"[^>]*>(.*?)</table>");
        List<Cell> headers = cells(first(table, "<thead[^>]*>(.*?)</thead>"), "th");
        List<List<Cell>> rows = matches(first(table, "<tbody[^>]*>(.*?)</tbody>"), "<tr\\b[^>]*>(.*?)</tr>")
                .stream().map(row -> cells(row, "td")).toList();
        return new Table(headers, rows);
    }

    /** Cells with unescaped text; sort arrows in headers are dropped. */
    private static List<Cell> cells(String html, String tag) {
        Matcher matcher = Pattern.compile("<" + tag + "\\b([^>]*)>(.*?)</" + tag + ">", Pattern.DOTALL)
                .matcher(html);
        List<Cell> found = new ArrayList<>();
        while (matcher.find()) {
            String text = HtmlUtils.htmlUnescape(matcher.group(2).replaceAll("<[^>]+>", ""))
                    .replaceAll("[↑↓]", "").strip();
            found.add(new Cell(matcher.group(1), text));
        }
        return found;
    }

    private static List<String> classes(String attributes) {
        return matches(attributes, "\\bclass=\"([^\"]*)\"").stream()
                .flatMap(value -> Arrays.stream(value.trim().split("\\s+")))
                .toList();
    }

    private static String first(String html, String regex) {
        List<String> found = matches(html, regex);
        assertThat(found).as("match for %s", regex).isNotEmpty();
        return found.get(0);
    }

    private static List<String> matches(String html, String regex) {
        Matcher matcher = Pattern.compile(regex, Pattern.DOTALL).matcher(html);
        List<String> found = new ArrayList<>();
        while (matcher.find()) {
            found.add(matcher.group(1));
        }
        return found;
    }
}
