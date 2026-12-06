package com.finance.app.infrastructure.adapter.in.web;

import com.finance.app.domain.exception.AccountImportException;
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
import java.util.stream.IntStream;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ImportControllerAccountsTest {

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("finance.storage.users-file", () -> tempDir.resolve("users.csv").toString());
        registry.add("finance.storage.accounts-file", () -> tempDir.resolve("accounts.csv").toString());
        registry.add("finance.anonymisation.mapping-file", () -> tempDir.resolve("m.json").toString());
    }

    @Autowired MockMvc mockMvc;
    @MockBean PreviewImportUseCase previewUseCase;
    @MockBean ConfirmImportUseCase confirmUseCase;

    private static final LocalDate DATE = LocalDate.of(2026, 10, 10);

    private static ImportDataType accounts() { return ImportDataType.valueOf("ACCOUNTS"); }

    private static PendingImport pending() {
        var rows = IntStream.rangeClosed(2, 20).mapToObj(i -> new ImportRow(i, new LinkedHashMap<String, String>())).toList();
        var preview = new ImportPreview(accounts(), "Bank accounts sheet", DATE, accounts().columns(), rows, List.of());
        return new PendingImport(preview, "payload");
    }

    private static MockMultipartFile file() {
        return new MockMultipartFile("file", "x.csv", "text/csv", "a,b".getBytes());
    }

    // T.IWA1
    @Test
    @WithMockUser
    void getImport_dataTypesIncludeAccounts() throws Exception {
        mockMvc.perform(get("/import"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"ACCOUNTS\"")))
                .andExpect(content().string(containsString(">Accounts<")));
    }

    // T.IWA2
    @Test
    @WithMockUser
    void postPreview_accountsUnrecognised_formatErrorListsAccountsFormats() throws Exception {
        given(previewUseCase.preview(eq(accounts()), any()))
                .willThrow(new UnrecognisedFormatException(List.of("Bank accounts sheet", "Finance App accounts CSV")));

        mockMvc.perform(multipart("/import/preview").file(file()).param("dataType", "ACCOUNTS").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("formatError", containsString("Bank accounts sheet")))
                .andExpect(model().attribute("formatError", containsString("Finance App accounts CSV")))
                .andExpect(model().attributeDoesNotExist("preview"));
    }

    // T.IWA3
    @Test
    @WithMockUser
    void postConfirm_accountsPending_redirectsToAccountsPageForDate() throws Exception {
        var p = pending();

        mockMvc.perform(post("/import/confirm").sessionAttr("pendingImport", p).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/accounts?asOfDate=2026-10-10&importSuccess=true&importCount=19"))
                .andExpect(request().sessionAttributeDoesNotExist("pendingImport"));

        verify(confirmUseCase).confirm(p);
    }

    // T.IWA4
    @Test
    @WithMockUser
    void postConfirm_accountImportException_rendersImportWithConfirmErrorAndKeepsPending() throws Exception {
        var p = pending();
        doThrow(new AccountImportException("boom")).when(confirmUseCase).confirm(p);

        mockMvc.perform(post("/import/confirm").sessionAttr("pendingImport", p).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(view().name("import"))
                .andExpect(model().attribute("confirmError", "boom"))
                .andExpect(model().attributeExists("preview"))
                .andExpect(model().attributeExists("dataTypes"))
                .andExpect(request().sessionAttribute("pendingImport", p))
                .andExpect(content().string(containsString("data-testid=\"import-confirm-error\"")));
    }
}
