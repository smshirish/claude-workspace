package com.finance.app.infrastructure.adapter.in.web;

import com.finance.app.domain.exception.AccountImportException;
import com.finance.app.domain.exception.CsvSchemaException;
import com.finance.app.domain.exception.CsvRowValidationException;
import com.finance.app.domain.model.AccountSortCriteria;
import com.finance.app.domain.model.AccountType;
import com.finance.app.domain.model.BankAccount;
import com.finance.app.domain.model.validation.RowValidationError;
import com.finance.app.domain.port.in.ImportAccountsUseCase;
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
import java.util.List;

import static org.mockito.BDDMockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class AccountControllerTest {

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void configureStorageFiles(DynamicPropertyRegistry registry) {
        registry.add("finance.storage.users-file", () -> tempDir.resolve("users.csv").toString());
        registry.add("finance.storage.accounts-file", () -> tempDir.resolve("accounts.csv").toString());
    }

    @Autowired
    MockMvc mockMvc;

    @MockBean
    ImportAccountsUseCase importAccountsUseCase;

    @MockBean
    SnapshotAwareGetAllAccountsUseCase snapshotAwareGetAllAccountsUseCase;

    // T6.1
    @Test
    @WithMockUser
    void getAccounts_returns200AndAccountsModelAttribute() throws Exception {
        var accounts = List.of(
                BankAccount.create("ING", "NL91ABNA0417164300", AccountType.CHECKING, new BigDecimal("500.00"), "EUR")
        );
        given(snapshotAwareGetAllAccountsUseCase.getAllAccounts(any(AccountSortCriteria.class))).willReturn(accounts);

        mockMvc.perform(get("/accounts"))
                .andExpect(status().isOk())
                .andExpect(view().name("accounts"))
                .andExpect(model().attributeExists("accounts"));
    }

    // T6.2
    @Test
    @WithMockUser
    void getAccounts_whenNoAccountsStored_renders200WithoutError() throws Exception {
        given(snapshotAwareGetAllAccountsUseCase.getAllAccounts(any(AccountSortCriteria.class))).willReturn(List.of());

        mockMvc.perform(get("/accounts"))
                .andExpect(status().isOk())
                .andExpect(view().name("accounts"))
                .andExpect(model().attribute("accounts", List.of()));
    }

    // T6.5
    @Test
    void getAccounts_unauthenticated_redirectsToLogin() throws Exception {
        mockMvc.perform(get("/accounts"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

}
