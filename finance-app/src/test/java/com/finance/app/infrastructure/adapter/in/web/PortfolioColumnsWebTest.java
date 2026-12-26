package com.finance.app.infrastructure.adapter.in.web;

import com.finance.app.domain.model.FxRates;
import com.finance.app.domain.model.Holding;
import com.finance.app.domain.model.HoldingsImport;
import com.finance.app.domain.model.IbkrTrade;
import com.finance.app.domain.port.out.FxRateConfigRepository;
import com.finance.app.domain.port.out.HoldingsRepository;
import com.finance.app.domain.port.out.TradeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** #29: FX Rate and Platform columns, asserted on the page rendered by the real portfolio service. */
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser
class PortfolioColumnsWebTest {

    private static final String HOLDINGS = "portfolio-holdings-table";
    private static final String PNL = "portfolio-pnl-table";

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void configureStorageFiles(DynamicPropertyRegistry registry) {
        registry.add("finance.storage.users-file", () -> tempDir.resolve("users.csv").toString());
        registry.add("finance.storage.accounts-file", () -> tempDir.resolve("accounts.csv").toString());
    }

    @Autowired MockMvc mockMvc;

    @MockBean HoldingsRepository holdingsRepository;
    @MockBean FxRateConfigRepository fxRateConfigRepository;
    @MockBean TradeRepository tradeRepository;

    // USD and EUR have configured rates; JPY has none, so it is converted at the fallback rate 1
    @BeforeEach
    void setUp() {
        var date = LocalDate.of(2024, 12, 1);
        given(fxRateConfigRepository.load()).willReturn(FxRates.of(Map.of(
                "USD", new BigDecimal("0.8765"),
                "EUR", new BigDecimal("0.9432"))));
        given(holdingsRepository.findLatest()).willReturn(Optional.of(new HoldingsImport("IBKR", date,
                List.of(position("IBKR", "AAPL", "USD", date), position("IBKR", "SAP", "EUR", date),
                        position("IBKR", "SONY", "JPY", date)))));
        given(tradeRepository.findAll()).willReturn(List.of(
                trade("MSFT", "USD"), trade("ASML", "EUR"), trade("NTDOY", "JPY")));
    }

    // T.COL1
    @Test
    void holdingsTable_fxRateColumn_showsRateOfEachRowsCurrency() throws Exception {
        assertRates(table(render(), HOLDINGS));
    }

    // T.COL2
    @Test
    void holdingsTable_platformIsLastColumn_andEveryRowShowsIbkr() throws Exception {
        Table holdings = table(render(), HOLDINGS);

        assertThat(holdings.headers()).last().isEqualTo("Platform");
        assertThat(holdings.rows()).hasSize(3).allSatisfy(row -> {
            assertThat(row).hasSameSizeAs(holdings.headers());
            assertThat(row).last().isEqualTo("IBKR");
        });
    }

    // T.COL6 (#35, R6): the Platform cell shows the holding's platform, not a fixed text
    @Test
    void holdingsTable_platformCell_showsPlatformOfHolding() throws Exception {
        var date = LocalDate.of(2024, 12, 1);
        given(holdingsRepository.findLatest()).willReturn(Optional.of(new HoldingsImport("UBS", date,
                List.of(position("UBS", "NESN", "USD", date), position("UBS", "ROG", "EUR", date)))));

        Table holdings = table(render(), HOLDINGS);

        assertThat(holdings.column("Platform")).containsExactly("UBS", "UBS");
    }

    // T.COL3
    @Test
    void pnlTable_fxRateColumn_showsRateOfEachRowsCurrency() throws Exception {
        assertRates(table(render(), PNL));
    }

    // T.COL4: same style = identical cell text for the same rate in both tables
    @Test
    void fxRateColumn_isFormattedTheSameInBothTables() throws Exception {
        String html = render();

        assertThat(table(html, PNL).column("FX Rate"))
                .containsExactlyElementsOf(table(html, HOLDINGS).column("FX Rate"));
    }

    // T.COL5: only the two new columns are added; existing ones keep order and values
    @Test
    void holdingsTable_existingColumnsKeepOrderAndValues() throws Exception {
        Table holdings = table(render(), HOLDINGS);
        List<String> existing = List.of("Symbol", "Description", "Asset Class", "Currency", "Quantity",
                "Cost Basis", "Mark Price", "Position Value", "Position Value (CHF)", "Unrealised PnL", "Unrealised PnL (CHF)",
                "Report Date");

        assertThat(holdings.headers()).contains("FX Rate", "Platform");
        assertThat(holdings.headers().stream()
                .filter(h -> !h.equals("FX Rate") && !h.equals("Platform")))
                .containsExactlyElementsOf(existing);
        assertThat(existing.stream().map(h -> holdings.column(h).get(0)))
                .containsExactly("AAPL", "AAPL Inc", "STK", "USD", "10", "1'500.00", "170.00",
                        "1'700.00", "1'490.05", "200.00", "175.30", "01.12.2024");
    }

    @Test
    void subtotals_areInTheColumnTheySum_andRowsSpanTheTable() throws Exception {
        String html = render();

        assertSubtotalUnder(html, HOLDINGS, "portfolio-holdings-subtotal", "Position Value (CHF)");
        assertSubtotalUnder(html, PNL, "portfolio-pnl-subtotal", "Realised PnL (CHF)");
    }

    private static void assertSubtotalUnder(String html, String tableId, String rowId, String header) {
        Table table = table(html, tableId);
        String row = first(html, "(<tr\\b[^>]*data-testid=\"" + rowId + "\"[^>]*>.*?</tr>)");
        List<String> byColumn = new ArrayList<>();  // one entry per spanned column
        Matcher cell = Pattern.compile("<td\\b([^>]*)>(.*?)</td>", Pattern.DOTALL).matcher(row);
        while (cell.find()) {
            Matcher span = Pattern.compile("colspan=\"(\\d+)\"").matcher(cell.group(1));
            int width = span.find() ? Integer.parseInt(span.group(1)) : 1;
            byColumn.addAll(java.util.Collections.nCopies(width,
                    org.springframework.web.util.HtmlUtils.htmlUnescape(cell.group(2)).strip()));
        }
        BigDecimal sum = table.column(header).stream()
                .map(v -> new BigDecimal(v.replace("'", ""))).reduce(BigDecimal.ZERO, BigDecimal::add);

        assertThat(byColumn).as(rowId).hasSameSizeAs(table.headers());
        assertThat(new BigDecimal(byColumn.get(table.headers().indexOf(header)).replace("'", "")))
                .as(rowId).isEqualByComparingTo(sum);
    }

    private static void assertRates(Table table) {
        assertThat(table.headers()).contains("FX Rate");
        assertThat(table.column("FX Rate"))
                .extracting(BigDecimal::new)
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("0.8765"), new BigDecimal("0.9432"), BigDecimal.ONE);
    }

    private static Holding position(String platform, String symbol, String currency, LocalDate date) {
        return new Holding(platform, symbol, symbol + " Inc", "STK", currency,
                new BigDecimal("10"), new BigDecimal("1500.00"), new BigDecimal("170.00"),
                new BigDecimal("1700.00"), new BigDecimal("200.00"), date);
    }

    private static IbkrTrade trade(String symbol, String currency) {
        return new IbkrTrade(symbol, LocalDateTime.of(2024, 11, 10, 9, 30),
                new BigDecimal("5"), new BigDecimal("150.00"), new BigDecimal("750.00"),
                new BigDecimal("-3.00"), new BigDecimal("100.00"), currency);
    }

    private String render() throws Exception {
        return mockMvc.perform(get("/portfolio"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    /** Header texts and body cell texts of one rendered table. */
    private record Table(List<String> headers, List<List<String>> rows) {
        List<String> column(String header) {
            int index = headers.indexOf(header);
            assertThat(index).as("column '%s' in %s", header, headers).isNotNegative();
            return rows.stream().map(row -> row.get(index)).toList();
        }
    }

    private static Table table(String html, String testId) {
        String table = first(html, "<table[^>]*data-testid=\"" + testId + "\"[^>]*>(.*?)</table>");
        List<String> headers = texts(first(table, "<thead[^>]*>(.*?)</thead>"), "th");
        List<List<String>> rows = matches(first(table, "<tbody[^>]*>(.*?)</tbody>"), "<tr\\b[^>]*>(.*?)</tr>")
                .stream().map(row -> texts(row, "td")).toList();
        return new Table(headers, rows);
    }

    private static List<String> texts(String html, String tag) {
        return matches(html, "<" + tag + "\\b[^>]*>(.*?)</" + tag + ">").stream()
                .map(cell -> org.springframework.web.util.HtmlUtils.htmlUnescape(
                        cell.replaceAll("<[^>]+>", "")).strip())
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
