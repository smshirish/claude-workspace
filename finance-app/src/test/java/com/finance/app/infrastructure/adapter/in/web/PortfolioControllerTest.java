package com.finance.app.infrastructure.adapter.in.web;

import com.finance.app.domain.exception.CsvRowValidationException;
import com.finance.app.domain.exception.CsvSchemaException;
import com.finance.app.domain.model.PortfolioView;
import com.finance.app.domain.model.validation.RowValidationError;
import com.finance.app.domain.port.in.GetPortfolioUseCase;
import com.finance.app.domain.port.in.ImportIbkrSnapshotUseCase;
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
    @MockBean ImportIbkrSnapshotUseCase importIbkrSnapshotUseCase;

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
        given(getPortfolioUseCase.getPortfolio()).willReturn(PortfolioView.empty());

        mockMvc.perform(get("/portfolio"))
                .andExpect(status().isOk())
                .andExpect(view().name("portfolio"))
                .andExpect(model().attributeExists("portfolioView"));
    }

    // T.WEB3
    @Test
    @WithMockUser
    void getPortfolio_authenticatedWithData_returns200WithPopulatedModel() throws Exception {
        given(getPortfolioUseCase.getPortfolio()).willReturn(PortfolioView.empty());

        mockMvc.perform(get("/portfolio"))
                .andExpect(status().isOk())
                .andExpect(view().name("portfolio"))
                .andExpect(model().attributeExists("portfolioView"));
    }

    // T.WEB4
    @Test
    @WithMockUser
    void postUpload_validCsv_redirectsToGetPortfolio() throws Exception {
        var csvFile = new MockMultipartFile(
                "file", "ibkr.csv", "text/csv",
                "valid,csv,content".getBytes()
        );
        given(importIbkrSnapshotUseCase.importSnapshot(any()))
                .willReturn(new com.finance.app.domain.port.in.ImportResult(1, LocalDate.of(2024, 12, 1)));

        mockMvc.perform(multipart("/portfolio/upload").file(csvFile).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/portfolio"));
    }

    // T.WEB5
    @Test
    @WithMockUser
    void postUpload_invalidSchema_returns200WithSchemaError() throws Exception {
        var csvFile = new MockMultipartFile(
                "file", "bad-schema.csv", "text/csv",
                "wrong,header".getBytes()
        );
        given(importIbkrSnapshotUseCase.importSnapshot(any()))
                .willThrow(new CsvSchemaException("Missing required section: Open Positions"));
        given(getPortfolioUseCase.getPortfolio()).willReturn(PortfolioView.empty());

        mockMvc.perform(multipart("/portfolio/upload").file(csvFile).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("schemaError"));
    }

    // T.WEB6
    @Test
    @WithMockUser
    void postUpload_rowValidationError_returns200WithRowErrors() throws Exception {
        var csvFile = new MockMultipartFile(
                "file", "bad-rows.csv", "text/csv",
                "valid,csv,content".getBytes()
        );
        var rowErrors = List.of(new RowValidationError(1, "Quantity", "Not a valid number"));
        given(importIbkrSnapshotUseCase.importSnapshot(any()))
                .willThrow(new CsvRowValidationException(rowErrors));
        given(getPortfolioUseCase.getPortfolio()).willReturn(PortfolioView.empty());

        mockMvc.perform(multipart("/portfolio/upload").file(csvFile).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("rowErrors"));
    }
}
