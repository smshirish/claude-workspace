package com.finance.app.infrastructure.adapter.in.web;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.hamcrest.Matchers.matchesPattern;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class NavUsernameTest {

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("finance.storage.users-file", () -> tempDir.resolve("users.csv").toString());
        registry.add("finance.storage.accounts-file", () -> tempDir.resolve("accounts.csv").toString());
        registry.add("finance.storage.ibkr-data-dir", () -> tempDir.toString());
        registry.add("finance.storage.fx-rates-file", () -> tempDir.resolve("fx-rates.json").toString());
    }

    @Autowired MockMvc mockMvc;

    // T.NAV1
    @ParameterizedTest
    @ValueSource(strings = {"/dashboard", "/accounts", "/portfolio", "/import"})
    @WithMockUser(username = "alice")
    void navHeader_doesNotShowWelcome(String page) throws Exception {
        String header = header(page);

        assertFalse(header.contains("Welcome"), header);
    }

    // T.NAV2
    @ParameterizedTest
    @ValueSource(strings = {"/dashboard", "/accounts", "/portfolio", "/import"})
    @WithMockUser(username = "alice")
    void navHeader_startsWithAppNameAndUsername(String page) throws Exception {
        String text = header(page).replaceAll("<[^>]*>", "").replaceAll("\\s+", " ").trim();

        assertTrue(text.startsWith("Finance (alice)"), text);
    }

    // T.NAV3
    @ParameterizedTest
    @ValueSource(strings = {"/dashboard", "/accounts", "/portfolio", "/import"})
    @WithMockUser(username = "alice")
    void navHeader_usernameElementHasTestId(String page) throws Exception {
        String header = header(page);
        Matcher element = Pattern
                .compile("(?s)<(\\w+)[^>]*data-testid=\"nav-username\"[^>]*>(.*?)</\\1>")
                .matcher(header);

        assertTrue(element.find(), header);
        assertTrue(element.group(2).contains("alice"), element.group());
    }

    // T.NAV4
    @Test
    @WithMockUser(username = "alice")
    void dashboard_keepsInPageWelcomeBackText() throws Exception {
        mockMvc.perform(get("/dashboard"))
                .andExpect(status().isOk())
                .andExpect(content().string(matchesPattern(
                        "(?s).*Welcome back, <strong>alice</strong>\\..*")));
    }

    private String header(String page) throws Exception {
        String html = mockMvc.perform(get(page))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Matcher header = Pattern.compile("(?s)<header[^>]*app-header.*?</header>").matcher(html);
        assertTrue(header.find(), "no shared nav header on " + page);
        return header.group();
    }
}
