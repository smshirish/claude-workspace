package com.finance.app.infrastructure.adapter.in.web;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** #32: upload, confirm and Portfolio view with the real beans on temp files. */
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser
class IbkrFxRatesImportWebTest {

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void configureStorageFiles(DynamicPropertyRegistry registry) {
        registry.add("finance.storage.users-file", () -> tempDir.resolve("users.csv").toString());
        registry.add("finance.storage.accounts-file", () -> tempDir.resolve("accounts.csv").toString());
        registry.add("finance.storage.ibkr-data-dir", () -> tempDir.resolve("ibkr").toString());
        registry.add("finance.storage.fx-rates-file", () -> tempDir.resolve("fx-rates.json").toString());
        registry.add("finance.storage.fx-pairs-file", () -> tempDir.resolve("FxRates.yaml").toString());
    }

    @Autowired MockMvc mockMvc;

    @BeforeEach
    void resetStorage() throws IOException {
        Path data = tempDir.resolve("ibkr");
        if (Files.exists(data)) {
            try (var files = Files.list(data)) {
                for (Path file : files.toList()) Files.delete(file);
            }
        }
        Files.writeString(tempDir.resolve("FxRates.yaml"), "pairs:\n  - USD/CHF\n  - EUR/CHF\n");
    }

    private static String positions(String symbol) {
        return "HEADER,POST,Symbol,Description,AssetClass,CurrencyPrimary,Quantity,CostBasisMoney,MarkPrice,PositionValue,FifoPnlUnrealized,ReportDate\n"
                + "DATA,POST," + symbol + ",Desc,STK,USD,1,1,1,100,10,04/12/2026\n";
    }

    private static String rates(String... rows) {
        StringBuilder section = new StringBuilder("HEADER,RATE,Date/Time,FromCurrency,ToCurrency,Rate\n");
        for (String row : rows) section.append("DATA,RATE,").append(row).append('\n');
        return section.toString();
    }

    private String preview(String content, MockHttpSession session) throws Exception {
        var file = new MockMultipartFile("file", "x.csv", "text/csv", content.getBytes(StandardCharsets.UTF_8));
        return mockMvc.perform(multipart("/import/preview").file(file).param("dataType", "PORTFOLIO")
                        .session(session).with(csrf()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private void importFile(String content) throws Exception {
        var session = new MockHttpSession();
        assertThat(preview(content, session)).doesNotContain("import-error-list");
        mockMvc.perform(post("/import/confirm").session(session).with(csrf()));
    }

    private String portfolio() throws Exception {
        return mockMvc.perform(get("/portfolio"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private static String rateDate(String html) {
        Matcher m = Pattern.compile("data-testid=\"portfolio-fx-rate-date\"[^>]*>([^<]*)<").matcher(html);
        return m.find() ? m.group(1).strip() : null;
    }

    // T.FXIMP1
    @Test
    void confirm_ratesStoredAndShownOnPortfolio() throws Exception {
        importFile(positions("AAA") + rates("04/12/2026,USD,CHF,0.85257"));

        String html = portfolio();

        assertThat(html).contains("0.8526", "85.26");
        assertThat(rateDate(html)).isEqualTo("04.12.2026");
        assertThat(tempDir.resolve("ibkr/ibkr-fx-rates.csv")).exists();
    }

    // T.FXIMP2
    @Test
    void laterImports_withoutRateSectionOrWithOlderRate_keepStoredRate() throws Exception {
        importFile(positions("AAA") + rates("04/12/2026,USD,CHF,0.85257"));

        importFile(positions("AAA"));
        importFile(positions("AAA") + rates("01/12/2026,USD,CHF,0.70000"));

        String html = portfolio();
        assertThat(html).contains("0.8526").doesNotContain("0.7000");
        assertThat(rateDate(html)).isEqualTo("04.12.2026");
    }

    // T.FXIMP3
    @Test
    void laterImportWithOnlyUsd_keepsEurRate() throws Exception {
        importFile(positions("AAA") + rates("02/12/2026,USD,CHF,0.81", "02/12/2026,EUR,CHF,0.92312"));

        importFile(positions("AAA") + rates("04/12/2026,USD,CHF,0.85257"));

        assertThat(Files.readString(tempDir.resolve("ibkr/ibkr-fx-rates.csv")))
                .contains("2026-12-04", "0.85257", "2026-12-02", "0.92312")
                .doesNotContain("0.81");
    }

    // T.FXIMP3b
    @Test
    void importWithIsoDates_savesPositionsAndRate() throws Exception {
        importFile((positions("AAA") + rates("04/12/2026,USD,CHF,0.85257")).replace("04/12/2026", "2026-12-04"));

        assertThat(portfolio()).contains("AAA", "0.8526");
    }

    // T.FXIMP4
    @ParameterizedTest
    @ValueSource(strings = {"04/12/2026,USD,CHF,0", "04/12/2026,USD,CHF,-1", "04/12/2026,USD,CHF,abc",
            "2026/12/04,USD,CHF,0.9"})
    void preview_invalidRate_showsErrorDisablesConfirmAndSavesNothing(String row) throws Exception {
        importFile(positions("AAA") + rates("03/12/2026,USD,CHF,0.85257"));
        var session = new MockHttpSession();

        String html = preview(positions("BBB") + rates(row), session);

        assertThat(html).contains("import-error-list", "import-error-4-");
        assertThat(html).containsPattern("<button[^>]*data-testid=\"import-confirm-button\"[^>]*disabled");
        mockMvc.perform(post("/import/confirm").session(session).with(csrf()));
        String after = portfolio();
        assertThat(after).contains("AAA", "0.8526").doesNotContain("BBB");
        assertThat(rateDate(after)).isEqualTo("03.12.2026");
    }
}
