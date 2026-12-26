package com.finance.app.infrastructure.adapter.in.web;

import com.finance.app.domain.model.PortfolioView;
import com.finance.app.domain.port.in.GetPortfolioUseCase;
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
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser
class PortfolioFxRateDateWebTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 4);

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void configureStorageFiles(DynamicPropertyRegistry registry) {
        registry.add("finance.storage.users-file", () -> tempDir.resolve("users.csv").toString());
        registry.add("finance.storage.accounts-file", () -> tempDir.resolve("accounts.csv").toString());
    }

    @Autowired MockMvc mockMvc;

    @MockBean GetPortfolioUseCase getPortfolioUseCase;

    private static PortfolioView.HoldingRow holding(String symbol, LocalDate rateDate) {
        BigDecimal one = BigDecimal.ONE;
        return new PortfolioView.HoldingRow("IBKR", symbol, "d", "STK", "USD", one, one, one, one, one, one,
                DATE, new BigDecimal("0.85257"), false, rateDate);
    }

    private static PortfolioView.RealisedPnlRow pnl(String symbol, LocalDate rateDate) {
        BigDecimal one = BigDecimal.ONE;
        return new PortfolioView.RealisedPnlRow(symbol, LocalDateTime.of(2026, 12, 4, 10, 0), one, one, one, one,
                one, one, "USD", new BigDecimal("0.85257"), false, rateDate);
    }

    // T.FXWEB1
    @Test
    void portfolio_fxRateCell_showsDateOnlyForIbkrRate() throws Exception {
        BigDecimal zero = BigDecimal.ZERO;
        given(getPortfolioUseCase.getPortfolio(org.mockito.ArgumentMatchers.any())).willReturn(new PortfolioView(
                List.of(),
                List.of(holding("IBKR", DATE), holding("JSON", null)),
                List.of(pnl("IBKR", DATE), pnl("JSON", null)),
                zero, zero, zero, zero));

        String html = mockMvc.perform(get("/portfolio"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        for (String table : List.of("portfolio-holdings-table", "portfolio-pnl-table")) {
            List<String> rows = rows(html, table);
            assertThat(rows).as(table).hasSize(2);
            assertThat(rows.get(0)).as(table).containsPattern(
                    "0\\.8526\\s*<span[^>]*data-testid=\"portfolio-fx-rate-date\"[^>]*>04\\.12\\.2026</span>");
            assertThat(rows.get(1)).as(table).contains("0.8526").doesNotContain("portfolio-fx-rate-date");
        }
    }

    private static List<String> rows(String html, String tableTestId) {
        Matcher body = Pattern.compile("<table[^>]*data-testid=\"" + tableTestId + "\".*?<tbody[^>]*>(.*?)</tbody>",
                Pattern.DOTALL).matcher(html);
        assertThat(body.find()).as(tableTestId).isTrue();
        return Pattern.compile("<tr\\b.*?</tr>", Pattern.DOTALL).matcher(body.group(1))
                .results().map(MatchResult::group).toList();
    }
}
