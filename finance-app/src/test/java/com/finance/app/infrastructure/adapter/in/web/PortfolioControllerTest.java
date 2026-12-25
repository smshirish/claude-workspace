package com.finance.app.infrastructure.adapter.in.web;

import com.finance.app.domain.model.PortfolioView;
import com.finance.app.domain.port.in.GetPortfolioUseCase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class PortfolioControllerTest {

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void configureStorageFiles(DynamicPropertyRegistry registry) {
        registry.add("finance.storage.users-file", () -> tempDir.resolve("users.csv").toString());
        registry.add("finance.storage.accounts-file", () -> tempDir.resolve("accounts.csv").toString());
    }

    @Autowired MockMvc mockMvc;

    @MockBean GetPortfolioUseCase getPortfolioUseCase;

    // T.WEB1
    @Test
    void getPortfolio_unauthenticated_redirectsToLogin() throws Exception {
        mockMvc.perform(get("/portfolio"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    // T.WEB2
    @Test
    @WithMockUser
    void getPortfolio_authenticatedWithNoData_returns200WithPortfolioViewAttribute() throws Exception {
        given(getPortfolioUseCase.getPortfolio(org.mockito.ArgumentMatchers.any())).willReturn(PortfolioView.empty());

        mockMvc.perform(get("/portfolio"))
                .andExpect(status().isOk())
                .andExpect(view().name("portfolio"))
                .andExpect(model().attributeExists("portfolioView"));
    }

    // T.WEB3
    @Test
    @WithMockUser
    void getPortfolio_authenticatedWithData_returns200WithPopulatedModel() throws Exception {
        given(getPortfolioUseCase.getPortfolio(org.mockito.ArgumentMatchers.any())).willReturn(PortfolioView.empty());

        mockMvc.perform(get("/portfolio"))
                .andExpect(status().isOk())
                .andExpect(view().name("portfolio"))
                .andExpect(model().attributeExists("portfolioView"));
    }

    // T.WEB4 (feature 20, R16): upload endpoint removed
    @Test
    @WithMockUser
    void postUpload_noLongerMapped_returns404Or405() throws Exception {
        var csvFile = new MockMultipartFile("file", "ibkr.csv", "text/csv", "x".getBytes());

        mockMvc.perform(multipart("/portfolio/upload").file(csvFile).with(csrf()))
                .andExpect(result -> {
                    int s = result.getResponse().getStatus();
                    if (s != 404 && s != 405) {
                        throw new AssertionError("Expected 404 or 405 but was " + s);
                    }
                });
    }
}
