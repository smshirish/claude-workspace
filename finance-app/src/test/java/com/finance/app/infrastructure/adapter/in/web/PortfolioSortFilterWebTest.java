package com.finance.app.infrastructure.adapter.in.web;

import com.finance.app.domain.model.PortfolioView;
import com.finance.app.domain.port.in.GetPortfolioUseCase;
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
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** B-37: sort, filter and stale-data warning on the IBKR holdings table. */
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser
class PortfolioSortFilterWebTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 25);
    private static final String STALE = "data-testid=\"portfolio-stale-warning\"";

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void configureStorageFiles(DynamicPropertyRegistry registry) {
        registry.add("finance.storage.users-file", () -> tempDir.resolve("users.csv").toString());
        registry.add("finance.storage.accounts-file", () -> tempDir.resolve("accounts.csv").toString());
    }

    @Autowired MockMvc mockMvc;
    @MockBean GetPortfolioUseCase getPortfolioUseCase;
    @MockBean Clock clock;

    @BeforeEach
    void setUp() {
        given(clock.instant()).willReturn(Instant.parse(TODAY + "T12:00:00Z"));
        given(clock.getZone()).willReturn(ZoneOffset.UTC);
        givenHoldings(TODAY);
    }

    @Test
    void sort_ordersRows_marksActiveColumn_andIgnoresUnknownField() throws Exception {
        String sorted = render("/portfolio?sortField=positionValue&sortDir=desc");
        assertThat(sorted.indexOf("<td>MSFT</td>")).isLessThan(sorted.indexOf("<td>AAPL</td>"));
        assertThat(sorted).contains("Position Value<span> ↓</span>").doesNotContain("Symbol<span>");

        String unknown = render("/portfolio?sortField=bogus");
        assertThat(unknown).doesNotContain("<span> ↑</span>", "<span> ↓</span>");
    }

    @Test
    void sortLinks_andClearLink_preserveTheOtherSetting() throws Exception {
        String html = render("/portfolio?symbol=%20aapl&sortField=symbol&sortDir=asc");

        assertThat(html).contains("sortField=symbol&amp;sortDir=desc&amp;symbol=%20aapl");
        assertThat(html).contains("href=\"/portfolio?sortField=symbol&amp;sortDir=asc\"");
    }

    @Test
    void filter_changesHoldingsSubtotal_butNotGrandTotal() throws Exception {
        String html = render("/portfolio?symbol=aapl");

        assertThat(html).contains("<td>AAPL</td>").doesNotContain("<td>MSFT</td>");
        assertThat(section(html, "portfolio-holdings-subtotal")).contains("filtered", "90.00");
        assertThat(section(html, "portfolio-grand-total\"")).contains("270.00");
    }

    @Test
    void filterWithoutMatches_saysSo_andKeepsTheFilterForm() throws Exception {
        String html = render("/portfolio?symbol=zzz");

        assertThat(html).contains("No holdings match the current filter.", "portfolio-filter-form")
                .doesNotContain("portfolio-holdings-table", "portfolio-holdings-empty");
    }

    @Test
    void staleWarning_onlyWhenReportIsMoreThan14DaysOld() throws Exception {
        givenHoldings(TODAY.minusDays(14));
        assertThat(render("/portfolio")).doesNotContain(STALE);

        givenHoldings(TODAY.minusDays(15));
        assertThat(render("/portfolio")).contains(STALE);
        assertThat(render("/portfolio?symbol=zzz")).contains(STALE);
    }

    @Test
    void noHoldings_showsNeitherFilterNorWarning() throws Exception {
        given(getPortfolioUseCase.getPortfolio(org.mockito.ArgumentMatchers.any())).willReturn(PortfolioView.empty());

        assertThat(render("/portfolio?symbol=x")).contains("portfolio-holdings-empty")
                .doesNotContain("portfolio-filter-form", STALE);
    }

    private void givenHoldings(LocalDate reportDate) {
        given(getPortfolioUseCase.getPortfolio(org.mockito.ArgumentMatchers.any())).willReturn(new PortfolioView(List.of(),
                List.of(row("AAPL", "100", reportDate), row("MSFT", "200", reportDate)), List.of(),
                BigDecimal.ZERO, new BigDecimal("270.00"), BigDecimal.ZERO, new BigDecimal("270.00")));
    }

    private static PortfolioView.HoldingRow row(String symbol, String value, LocalDate reportDate) {
        var one = BigDecimal.ONE;
        return new PortfolioView.HoldingRow("IBKR", symbol, "d", "STK", "USD", one, one, one,
                new BigDecimal(value), one, one, reportDate, new BigDecimal("0.9"), false);
    }

    private static String section(String html, String testId) {
        int start = html.indexOf("data-testid=\"" + testId);
        return html.substring(start, html.indexOf("</tr>", start));
    }

    private String render(String url) throws Exception {
        return mockMvc.perform(get(java.net.URI.create(url))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }
}
