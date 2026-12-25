package com.finance.app.infrastructure.adapter.in.web;

import com.finance.app.domain.model.AccountSortCriteria;
import com.finance.app.domain.model.AccountType;
import com.finance.app.domain.model.BankAccount;
import com.finance.app.domain.model.ImportRecord;
import com.finance.app.domain.port.in.GetAccountImportsUseCase;
import com.finance.app.domain.port.in.SnapshotAwareGetAllAccountsUseCase;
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

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class AccountControllerImportLinkTest {

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("finance.storage.users-file", () -> tempDir.resolve("users.csv").toString());
        registry.add("finance.storage.accounts-file", () -> tempDir.resolve("accounts.csv").toString());
    }

    @Autowired MockMvc mockMvc;
    @MockBean SnapshotAwareGetAllAccountsUseCase getAll;
    @MockBean GetAccountImportsUseCase getAccountImports;

    // T.ACL1
    @Test
    @WithMockUser
    void getAccounts_hasNoOwnImportLinkOrUploadForm() throws Exception {
        given(getAll.getAllAccounts(any(AccountSortCriteria.class))).willReturn(List.of(
                BankAccount.create("ING", "N1", AccountType.CHECKING, new BigDecimal("5"), "EUR")));

        mockMvc.perform(get("/accounts"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("data-testid=\"accounts-import-link\""))))
                .andExpect(content().string(not(containsString("accounts-import-form"))));
    }

    // T.ACL4
    @Test
    @WithMockUser
    void getAccounts_navImportLinkOpensImportPage() throws Exception {
        given(getAll.getAllAccounts(any(AccountSortCriteria.class))).willReturn(List.of());

        mockMvc.perform(get("/accounts"))
                .andExpect(status().isOk())
                .andExpect(content().string(matchesPattern(
                        "(?s).*<a href=\"/import\"[^>]*data-testid=\"nav-import-link\".*")));
        mockMvc.perform(get("/import"))
                .andExpect(status().isOk())
                .andExpect(view().name("import"));
    }

    // T.ACL5
    @Test
    @WithMockUser
    void getAccounts_afterImport_showsImportedMessage() throws Exception {
        given(getAccountImports.getAccountImports()).willReturn(List.of(
                new ImportRecord("2026-10-10_20261011T080000000", LocalDate.of(2026, 10, 10),
                        java.time.LocalDateTime.of(2026, 10, 11, 8, 0))));

        mockMvc.perform(get("/accounts")
                        .param("asOfDate", "2026-10-10")
                        .param("importSuccess", "true")
                        .param("importCount", "19"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Imported 19 accounts for 2026-10-10")));
    }

    // T.ACL2
    @Test
    @WithMockUser
    void getAccounts_emptyState_hasEmptyImportLink() throws Exception {
        given(getAll.getAllAccounts(any(AccountSortCriteria.class))).willReturn(List.of());

        mockMvc.perform(get("/accounts"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("No accounts imported yet.")))
                .andExpect(content().string(matchesPattern(
                        "(?s).*<a href=\"/import\" data-testid=\"accounts-empty-import-link\">Import accounts</a>.*")));
    }

    // T.ACL3
    @Test
    @WithMockUser
    void postAccountsImport_endpointRemoved() throws Exception {
        var file = new MockMultipartFile("file", "a.csv", "text/csv", "x".getBytes());
        int status = mockMvc.perform(multipart("/accounts/import").file(file).with(csrf()))
                .andReturn().getResponse().getStatus();
        assertTrue(status >= 400, "expected 4xx/5xx but was " + status);
    }
}
