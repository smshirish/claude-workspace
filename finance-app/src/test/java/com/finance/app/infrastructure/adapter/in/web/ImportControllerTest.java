package com.finance.app.infrastructure.adapter.in.web;

import com.finance.app.domain.exception.UnrecognisedFormatException;
import com.finance.app.domain.model.importing.*;
import com.finance.app.domain.port.in.ConfirmImportUseCase;
import com.finance.app.domain.port.in.PreviewImportUseCase;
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
import java.util.LinkedHashMap;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ImportControllerTest {

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void configureStorageFiles(DynamicPropertyRegistry registry) {
        registry.add("finance.storage.users-file", () -> tempDir.resolve("users.csv").toString());
        registry.add("finance.storage.accounts-file", () -> tempDir.resolve("accounts.csv").toString());
    }

    @Autowired MockMvc mockMvc;

    @MockBean PreviewImportUseCase previewUseCase;
    @MockBean ConfirmImportUseCase confirmUseCase;

    private static final LocalDate DATE = LocalDate.of(2026, 12, 4);

    private static PendingImport pending(boolean withErrors) {
        var errors = withErrors ? List.of(new ImportError(2, "Quantity", "Not a number: 'x'")) : List.<ImportError>of();
        var preview = new ImportPreview(ImportDataType.PORTFOLIO, "Fake Format", DATE,
                ImportDataType.PORTFOLIO.columns(), List.of(new ImportRow(2, new LinkedHashMap<>())), errors);
        return new PendingImport(preview, withErrors ? null : "payload");
    }

    private static MockMultipartFile file() {
        return new MockMultipartFile("file", "x.csv", "text/csv", "a,b".getBytes());
    }

    // T.IWEB1
    @Test
    @WithMockUser
    void getImport_authenticated_rendersImportViewWithDataTypes() throws Exception {
        mockMvc.perform(get("/import"))
                .andExpect(status().isOk())
                .andExpect(view().name("import"))
                .andExpect(model().attributeExists("dataTypes"));
    }

    // T.IWEB2
    @Test
    void getImport_unauthenticated_redirectsToLogin() throws Exception {
        mockMvc.perform(get("/import"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    // T.IWEB3
    @Test
    @WithMockUser
    void postPreview_validResult_storesPendingInSessionAndPreviewInModel() throws Exception {
        var p = pending(false);
        given(previewUseCase.preview(eq(ImportDataType.PORTFOLIO), any())).willReturn(p);

        mockMvc.perform(multipart("/import/preview").file(file()).param("dataType", "PORTFOLIO").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(view().name("import"))
                .andExpect(model().attributeExists("preview"))
                .andExpect(request().sessionAttribute("pendingImport", p));
    }

    // T.IWEB4
    @Test
    @WithMockUser
    void postPreview_unrecognisedFormat_setsFormatErrorNoPreviewNoPending() throws Exception {
        given(previewUseCase.preview(eq(ImportDataType.PORTFOLIO), any()))
                .willThrow(new UnrecognisedFormatException(List.of("IBKR Flex Query", "IBKR Activity Statement")));

        mockMvc.perform(multipart("/import/preview").file(file()).param("dataType", "PORTFOLIO")
                        .sessionAttr("pendingImport", pending(false)).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("formatError"))
                .andExpect(model().attributeDoesNotExist("preview"))
                .andExpect(request().sessionAttributeDoesNotExist("pendingImport"));
    }

    // T.IWEB5
    @Test
    @WithMockUser
    void postPreview_withoutCsrf_returns403() throws Exception {
        mockMvc.perform(multipart("/import/preview").file(file()).param("dataType", "PORTFOLIO"))
                .andExpect(status().isForbidden());
    }

    // T.IWEB6
    @Test
    @WithMockUser
    void postConfirm_validPending_confirmsRedirectsToPortfolioAndClearsSession() throws Exception {
        var p = pending(false);

        mockMvc.perform(post("/import/confirm").sessionAttr("pendingImport", p).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/portfolio"))
                .andExpect(request().sessionAttributeDoesNotExist("pendingImport"));

        verify(confirmUseCase).confirm(p);
    }

    // T.IWEB7
    @Test
    @WithMockUser
    void postConfirm_pendingWithErrors_redirectsToImportWithoutConfirm() throws Exception {
        mockMvc.perform(post("/import/confirm").sessionAttr("pendingImport", pending(true)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/import"));

        verify(confirmUseCase, never()).confirm(any());
    }

    // T.IWEB8
    @Test
    @WithMockUser
    void postConfirm_noPending_redirectsToImportWithoutConfirm() throws Exception {
        mockMvc.perform(post("/import/confirm").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/import"));

        verify(confirmUseCase, never()).confirm(any());
    }

    // ---- #21 trades ----

    private static PendingImport tradesPending() {
        var rows = List.of(new ImportRow(2, new LinkedHashMap<>()), new ImportRow(3, new LinkedHashMap<>()));
        var range = new DateRange(LocalDate.of(2026, 1, 5), DATE);
        var preview = com.finance.app.testsupport.TradeTestSupport.preview(
                com.finance.app.testsupport.TradeTestSupport.trades(), "IBKR Flex Query Trades",
                DATE, rows, List.of(), range);
        return new PendingImport(preview, List.of());
    }

    // T.IWEB9
    @Test
    @WithMockUser
    void postPreview_tradesType_modelHasFormatRangeAndRowCount_andRendersDateRange() throws Exception {
        var p = tradesPending();
        given(previewUseCase.preview(eq(com.finance.app.testsupport.TradeTestSupport.trades()), any())).willReturn(p);

        mockMvc.perform(multipart("/import/preview").file(file()).param("dataType", "TRADES").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(view().name("import"))
                .andExpect(model().attribute("preview", p.preview()))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("IBKR Flex Query Trades")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data-testid=\"import-date-range\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("2026-01-05 to 2026-12-04")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(">2<")));
    }

    // T.IWEB10
    @Test
    @WithMockUser
    void postPreview_tradesTypeUnrecognised_formatErrorMentionsTradesFormat() throws Exception {
        given(previewUseCase.preview(eq(com.finance.app.testsupport.TradeTestSupport.trades()), any()))
                .willThrow(new UnrecognisedFormatException(List.of("IBKR Flex Query Trades")));

        mockMvc.perform(multipart("/import/preview").file(file()).param("dataType", "TRADES").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("formatError",
                        org.hamcrest.Matchers.containsString("IBKR Flex Query Trades")))
                .andExpect(model().attributeDoesNotExist("preview"));
    }

    // T.IWEB11
    @Test
    @WithMockUser
    void getImport_dataTypesIncludeTradesOption() throws Exception {
        mockMvc.perform(get("/import"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("dataTypes",
                        org.hamcrest.Matchers.hasItemInArray(
                                org.hamcrest.Matchers.hasToString("TRADES"))))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("value=\"TRADES\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(">Trades<")));
    }

    // T.IWEB12
    @Test
    @WithMockUser
    void postConfirm_tradesPending_redirectsToPortfolioAndConfirms() throws Exception {
        var p = tradesPending();

        mockMvc.perform(post("/import/confirm").sessionAttr("pendingImport", p).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/portfolio"))
                .andExpect(request().sessionAttributeDoesNotExist("pendingImport"));

        verify(confirmUseCase).confirm(p);
    }
}
