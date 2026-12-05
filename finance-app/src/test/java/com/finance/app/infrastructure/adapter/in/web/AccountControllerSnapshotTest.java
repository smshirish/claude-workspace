package com.finance.app.infrastructure.adapter.in.web;

import com.finance.app.domain.exception.AccountImportException;
import com.finance.app.domain.model.AccountSortCriteria;
import com.finance.app.domain.model.AccountType;
import com.finance.app.domain.model.BankAccount;
import com.finance.app.domain.port.in.FilterAccountsUseCase;
import com.finance.app.domain.port.in.GetAllAccountsUseCase;
import com.finance.app.domain.port.in.GetSnapshotDatesUseCase;
import com.finance.app.domain.port.in.ImportAccountsUseCase;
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
import java.util.Collections;
import com.finance.app.domain.port.in.ImportResult;
import java.util.List;

import static org.mockito.BDDMockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Failing MockMvc tests for Feature E — AsOfDateVersioning (plan §4, AccountControllerSnapshotTest).
 *
 * RUNTIME FAILURE EXPECTED until:
 *  - AccountController wires GetSnapshotDatesUseCase and sets snapshotDates/selectedAsOfDate in model
 *  - showAccounts() respects ?asOfDate param and calls snapshot-aware use case overloads
 *  - importAccounts() redirect includes ?asOfDate=&importSuccess=true&importCount=N
 *  - importAccounts() return type becomes ImportResult
 */
@SpringBootTest
@AutoConfigureMockMvc
class AccountControllerSnapshotTest {

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void configureStorageFiles(DynamicPropertyRegistry registry) {
        registry.add("finance.storage.users-file", () -> tempDir.resolve("users.csv").toString());
        registry.add("finance.storage.accounts-file", () -> tempDir.resolve("accounts.csv").toString());
    }

    @Autowired MockMvc mockMvc;

    @MockBean ImportAccountsUseCase importAccountsUseCase;
    @MockBean GetAllAccountsUseCase getAllAccountsUseCase;
    @MockBean FilterAccountsUseCase filterAccountsUseCase;
    @MockBean GetSnapshotDatesUseCase getSnapshotDatesUseCase;

    private static final LocalDate AUG_31 = LocalDate.of(2026, 8, 31);
    private static final LocalDate SEP_30 = LocalDate.of(2026, 9, 30);

    private static final BankAccount CHASE = BankAccount.create(
            "Chase", "000111222", AccountType.SAVINGS, new BigDecimal("500.00"), "USD");
    private static final BankAccount ALLY = BankAccount.create(
            "Ally", "666777888", AccountType.SAVINGS, new BigDecimal("800.00"), "USD");

    // C-1: GET /accounts; getSnapshotDates returns [] → snapshotDates empty; selectedAsOfDate absent
    @Test
    @WithMockUser
    void getAccounts_noSnapshots_snapshotDatesEmptyAndSelectedAsOfDateAbsent() throws Exception {
        given(getSnapshotDatesUseCase.getSnapshotDates()).willReturn(Collections.emptyList());
        given(getAllAccountsUseCase.getAllAccounts(any(AccountSortCriteria.class))).willReturn(List.of());

        mockMvc.perform(get("/accounts"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("snapshotDates", Collections.emptyList()))
                .andExpect(model().attributeDoesNotExist("selectedAsOfDate"));
    }

    // C-2: GET /accounts; getSnapshotDates returns [2026-09-30, 2026-08-31] → selectedAsOfDate=2026-09-30
    @Test
    @WithMockUser
    void getAccounts_withSnapshots_defaultsToLatestSnapshot() throws Exception {
        given(getSnapshotDatesUseCase.getSnapshotDates()).willReturn(List.of(SEP_30, AUG_31));
        given(getAllAccountsUseCase.getAllAccounts(any(AccountSortCriteria.class)))
                .willReturn(List.of(CHASE, ALLY));

        mockMvc.perform(get("/accounts"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("selectedAsOfDate", SEP_30))
                .andExpect(model().attributeExists("snapshotDates"));
    }

    // C-3: GET /accounts?asOfDate=2026-08-31; dates [2026-09-30, 2026-08-31] → selectedAsOfDate=2026-08-31
    @Test
    @WithMockUser
    void getAccounts_withAsOfDateParam_selectsMatchingSnapshot() throws Exception {
        given(getSnapshotDatesUseCase.getSnapshotDates()).willReturn(List.of(SEP_30, AUG_31));
        given(getAllAccountsUseCase.getAllAccounts(any(AccountSortCriteria.class)))
                .willReturn(List.of(CHASE));

        mockMvc.perform(get("/accounts").param("asOfDate", "2026-08-31"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("selectedAsOfDate", AUG_31));
    }

    // C-4: GET /accounts?asOfDate=invalid; dates [2026-09-30] → falls back to 2026-09-30; no error
    @Test
    @WithMockUser
    void getAccounts_invalidAsOfDateParam_fallsBackToLatest() throws Exception {
        given(getSnapshotDatesUseCase.getSnapshotDates()).willReturn(List.of(SEP_30));
        given(getAllAccountsUseCase.getAllAccounts(any(AccountSortCriteria.class)))
                .willReturn(List.of(CHASE));

        mockMvc.perform(get("/accounts").param("asOfDate", "invalid"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("selectedAsOfDate", SEP_30));
    }

    // C-5: GET /accounts?asOfDate=9999-12-31; dates [2026-09-30] (not in list) → falls back to 2026-09-30
    @Test
    @WithMockUser
    void getAccounts_asOfDateNotInSnapshotList_fallsBackToLatest() throws Exception {
        given(getSnapshotDatesUseCase.getSnapshotDates()).willReturn(List.of(SEP_30));
        given(getAllAccountsUseCase.getAllAccounts(any(AccountSortCriteria.class)))
                .willReturn(List.of(CHASE));

        mockMvc.perform(get("/accounts").param("asOfDate", "9999-12-31"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("selectedAsOfDate", SEP_30));
    }

    // C-6: GET /accounts?importSuccess=true&importCount=3&asOfDate=2026-09-30 → importSuccess=true; importCount=3; selectedAsOfDate=2026-09-30
    @Test
    @WithMockUser
    void getAccounts_importSuccessParams_setsImportSuccessAndImportCountInModel() throws Exception {
        given(getSnapshotDatesUseCase.getSnapshotDates()).willReturn(List.of(SEP_30));
        given(getAllAccountsUseCase.getAllAccounts(any(AccountSortCriteria.class)))
                .willReturn(List.of(CHASE));

        mockMvc.perform(get("/accounts")
                        .param("importSuccess", "true")
                        .param("importCount", "3")
                        .param("asOfDate", "2026-09-30"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("importSuccess", true))
                .andExpect(model().attribute("importCount", 3))
                .andExpect(model().attribute("selectedAsOfDate", SEP_30));
    }

    // C-7: POST /accounts/import success; importAccounts returns ImportResult(3, 2026-09-30) →
    //       redirect to /accounts?asOfDate=2026-09-30&importSuccess=true&importCount=3
    @Test
    @WithMockUser
    void importAccounts_success_redirectsWithAsOfDateAndImportSuccessParams() throws Exception {
        given(importAccountsUseCase.importAccounts(any())).willReturn(new ImportResult(3, SEP_30));

        var csvFile = new MockMultipartFile(
                "file", "accounts.csv", "text/csv",
                "bankName,accountNumber,accountType,balance,currency,asOfDate\nChase,000111222,SAVINGS,500.00,USD,2026-09-30".getBytes()
        );

        mockMvc.perform(multipart("/accounts/import").file(csvFile).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/accounts?asOfDate=2026-09-30&importSuccess=true&importCount=3"));
    }

    // C-8: POST /accounts/import; importAccounts throws AccountImportException("All rows must share the same asOfDate")
    //       → importError present; accounts present (empty list); no redirect
    @Test
    @WithMockUser
    void importAccounts_mixedDateException_rendersImportErrorWithAccounts() throws Exception {
        given(importAccountsUseCase.importAccounts(any()))
                .willThrow(new AccountImportException("All rows must share the same asOfDate"));
        given(getAllAccountsUseCase.getAllAccounts(any(AccountSortCriteria.class))).willReturn(List.of());
        given(getSnapshotDatesUseCase.getSnapshotDates()).willReturn(List.of());

        var csvFile = new MockMultipartFile(
                "file", "mixed.csv", "text/csv",
                "bankName,accountNumber,accountType,balance,currency,asOfDate\nChase,000111222,SAVINGS,500.00,USD,2026-08-31\nAlly,666777888,SAVINGS,800.00,USD,2026-09-30".getBytes()
        );

        mockMvc.perform(multipart("/accounts/import").file(csvFile).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("importError"))
                .andExpect(model().attributeExists("accounts"));
    }
}
