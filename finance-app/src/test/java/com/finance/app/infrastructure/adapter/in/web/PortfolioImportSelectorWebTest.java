package com.finance.app.infrastructure.adapter.in.web;

import com.finance.app.domain.model.HoldingsImportRecord;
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
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** ImportedAtSnapshots (#34): import selector, imported-at display and stale warning on /portfolio. */
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser
class PortfolioImportSelectorWebTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 25);
    private static final String STALE = "data-testid=\"portfolio-stale-warning\"";

    private static final HoldingsImportRecord NEW = new HoldingsImportRecord("2026-12-01_20261202T101500000",
            LocalDate.of(2026, 12, 1), LocalDateTime.of(2026, 12, 2, 10, 15), "IBKR");
    private static final HoldingsImportRecord OLD = new HoldingsImportRecord("2026-11-01_20261102T081000000",
            LocalDate.of(2026, 11, 1), LocalDateTime.of(2026, 11, 2, 8, 10), "IBKR");
    private static final HoldingsImportRecord LEGACY = new HoldingsImportRecord("2026-10-01",
            LocalDate.of(2026, 10, 1), null, "IBKR");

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
        given(getPortfolioUseCase.getPortfolioImports()).willReturn(List.of(NEW, OLD, LEGACY));
        given(getPortfolioUseCase.getPortfolio(any())).willReturn(view(NEW.date()));
        given(getPortfolioUseCase.getPortfolio(eq(OLD.id()))).willReturn(view(OLD.date()));
    }

    // PS1: selector lists every import, newest first, with imported-at and report date
    @Test
    void selector_listsImportsWithTimestampAndReportDate() throws Exception {
        mockMvc.perform(get("/portfolio"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("portfolioImports"))
                .andExpect(model().attribute("selectedImportId", NEW.id()));

        String html = render("/portfolio");
        assertThat(html).contains("portfolio-import-form", "portfolio-import-select",
                "portfolio-import-option-" + NEW.id(), "portfolio-import-option-" + OLD.id(),
                "portfolio-import-option-" + LEGACY.id(),
                "Imported 02.12.2026 10:15", "report 01.12.2026",
                "Imported 02.11.2026 08:10", "report 01.11.2026");
        assertThat(html.indexOf("portfolio-import-option-" + NEW.id()))
                .isLessThan(html.indexOf("portfolio-import-option-" + OLD.id()));
    }

    // PS2: legacy import without timestamp is labelled unknown
    @Test
    void legacyImport_isLabelledUnknown() throws Exception {
        assertThat(render("/portfolio")).contains("Imported unknown", "report 01.10.2026");
    }

    // PS3: default view shows the newest import's imported-at
    @Test
    void default_showsImportedAtOfNewestImport() throws Exception {
        assertThat(render("/portfolio")).contains("portfolio-imported-at", "Imported: 02.12.2026 10:15");
        then(getPortfolioUseCase).should().getPortfolio(any());
    }

    // PS4: ?importId selects an earlier import
    @Test
    void importIdParam_loadsThatImport() throws Exception {
        mockMvc.perform(get("/portfolio").param("importId", OLD.id()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("selectedImportId", OLD.id()));

        assertThat(render("/portfolio?importId=" + OLD.id())).contains("Imported: 02.11.2026 08:10");
        then(getPortfolioUseCase).should(org.mockito.Mockito.atLeastOnce()).getPortfolio(eq(OLD.id()));
    }

    // PS5: unknown or malformed importId → default import, HTTP 200
    @Test
    void bogusImportId_fallsBackToDefault() throws Exception {
        for (String bad : new String[]{"bogus", "..%2F..%2Fetc", "2026-13-45", "%20"}) {
            mockMvc.perform(get("/portfolio?importId=" + bad))
                    .andExpect(status().isOk())
                    .andExpect(model().attribute("selectedImportId", NEW.id()));
        }
    }

    // PS6: stale warning only for the default import (R12)
    @Test
    void staleWarning_onlyOnDefaultImport() throws Exception {
        given(getPortfolioUseCase.getPortfolio(any())).willReturn(view(TODAY.minusDays(30)));
        assertThat(render("/portfolio")).contains(STALE);
    }

    @Test
    void staleWarning_notShownForEarlierImport() throws Exception {
        given(getPortfolioUseCase.getPortfolio(eq(OLD.id()))).willReturn(view(TODAY.minusDays(60)));
        assertThat(render("/portfolio?importId=" + OLD.id())).doesNotContain(STALE);
    }

    // PS7: sort links and clear link carry importId
    @Test
    void sortAndClearLinks_carryImportId() throws Exception {
        String html = render("/portfolio?importId=" + OLD.id() + "&symbol=aapl&sortField=symbol&sortDir=asc");

        assertThat(html).contains("importId=" + OLD.id());
        assertThat(html).contains("sortField=symbol&amp;sortDir=desc");
    }

    // PS8: selector form keeps sort/filter as hidden fields; filter form keeps importId
    @Test
    void selectorForm_keepsSortAndFilter_filterFormKeepsImportId() throws Exception {
        String html = render("/portfolio?importId=" + OLD.id() + "&symbol=aapl&sortField=symbol&sortDir=asc");

        String selector = html.substring(html.indexOf("portfolio-import-form"));
        selector = selector.substring(0, selector.indexOf("</form>"));
        assertThat(selector).contains("name=\"sortField\"", "name=\"sortDir\"", "name=\"symbol\"",
                "name=\"assetClass\"", "value=\"aapl\"");

        String filter = html.substring(html.indexOf("portfolio-filter-form"));
        filter = filter.substring(0, filter.indexOf("</form>"));
        assertThat(filter).contains("name=\"importId\"", "value=\"" + OLD.id() + "\"");
    }

    // PS9: no imports → no selector, no imported-at line
    @Test
    void noImports_showsNoSelector() throws Exception {
        given(getPortfolioUseCase.getPortfolioImports()).willReturn(List.of());
        given(getPortfolioUseCase.getPortfolio(any())).willReturn(PortfolioView.empty());

        assertThat(render("/portfolio")).doesNotContain("portfolio-import-form", "portfolio-imported-at");
    }

    private static PortfolioView view(LocalDate reportDate) {
        var one = BigDecimal.ONE;
        var row = new PortfolioView.HoldingRow("IBKR", "AAPL", "d", "STK", "USD", one, one, one,
                new BigDecimal("100"), one, one, reportDate, new BigDecimal("0.9"), false);
        return new PortfolioView(List.of(), List.of(row), List.of(),
                BigDecimal.ZERO, new BigDecimal("90.00"), BigDecimal.ZERO, new BigDecimal("90.00"));
    }

    private String render(String url) throws Exception {
        return mockMvc.perform(get(java.net.URI.create(url))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }
}
