package com.finance.app.infrastructure.adapter.in.web;

import com.finance.app.domain.exception.AccountImportException;
import com.finance.app.domain.model.AccountFilterCriteria;
import com.finance.app.domain.model.AccountSortCriteria;
import com.finance.app.domain.model.AccountType;
import com.finance.app.domain.model.BankAccount;
import com.finance.app.domain.port.in.GetSnapshotDatesUseCase;
import com.finance.app.domain.port.in.ImportAccountsUseCase;
import com.finance.app.domain.port.in.ImportResult;
import com.finance.app.domain.port.in.SnapshotAwareFilterAccountsUseCase;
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
import java.util.Collections;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Failing MockMvc tests for Feature E — AsOfDateVersioning (plan §4, AccountControllerSnapshotTest).
 *
 * RUNTIME FAILURE EXPECTED until ALL of the following are fixed:
 *  1. AccountBeanConfig declares SnapshotAwareGetAllAccountsUseCase and SnapshotAwareFilterAccountsUseCase beans
 *     (currently returns base interface types → @MockBean SnapshotAware* adds a second bean → ambiguous context)
 *  2. AccountController injects SnapshotAwareGetAllAccountsUseCase / SnapshotAwareFilterAccountsUseCase and
 *     calls the two-arg overloads when selectedDate != null
 *  3. When selectedDate == null (no snapshots) → controller returns emptyList without calling any accounts-loading method
 *  4. accounts.html: snapshot dropdown (data-testid="snapshot-date-select") rendered when snapshotDates non-empty
 *  5. accounts.html: import-success-banner (data-testid="import-success-banner") rendered when importSuccess=true
 *  6. accounts.html: sort link hrefs include &asOfDate= when selectedAsOfDate is set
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
    @MockBean SnapshotAwareGetAllAccountsUseCase snapshotAwareGetAllAccountsUseCase;
    @MockBean SnapshotAwareFilterAccountsUseCase snapshotAwareFilterAccountsUseCase;
    @MockBean GetSnapshotDatesUseCase getSnapshotDatesUseCase;

    private static final LocalDate AUG_31 = LocalDate.of(2026, 8, 31);
    private static final LocalDate SEP_30 = LocalDate.of(2026, 9, 30);

    private static final BankAccount CHASE = BankAccount.create(
            "Chase", "000111222", AccountType.SAVINGS, new BigDecimal("500.00"), "USD");
    private static final BankAccount ALLY = BankAccount.create(
            "Ally", "666777888", AccountType.SAVINGS, new BigDecimal("800.00"), "USD");

    // C-1: no snapshots → accounts = emptyList without calling any accounts-loading method; no snapshot dropdown
    @Test
    @WithMockUser
    void getAccounts_noSnapshots_emptyAccountsWithoutCallingLoadMethods() throws Exception {
        given(getSnapshotDatesUseCase.getSnapshotDates()).willReturn(Collections.emptyList());

        mockMvc.perform(get("/accounts"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("snapshotDates", Collections.emptyList()))
                .andExpect(model().attributeDoesNotExist("selectedAsOfDate"))
                .andExpect(model().attribute("accounts", Collections.emptyList()))
                .andExpect(content().string(not(containsString("snapshot-date-select"))));

        then(snapshotAwareGetAllAccountsUseCase).should(never()).getAllAccounts(any(AccountSortCriteria.class));
        then(snapshotAwareGetAllAccountsUseCase).should(never()).getAllAccounts(any(AccountSortCriteria.class), any(LocalDate.class));
        then(snapshotAwareFilterAccountsUseCase).should(never()).filterAccounts(any(AccountFilterCriteria.class));
        then(snapshotAwareFilterAccountsUseCase).should(never()).filterAccounts(any(AccountFilterCriteria.class), any(LocalDate.class));
    }

    // C-2: snapshots exist → snapshot-aware getAllAccounts called with selectedDate; snapshot dropdown rendered
    @Test
    @WithMockUser
    void getAccounts_withSnapshots_callsSnapshotAwareGetAllAndRendersDropdown() throws Exception {
        given(getSnapshotDatesUseCase.getSnapshotDates()).willReturn(List.of(SEP_30, AUG_31));
        given(snapshotAwareGetAllAccountsUseCase.getAllAccounts(any(AccountSortCriteria.class), eq(SEP_30)))
                .willReturn(List.of(CHASE, ALLY));

        mockMvc.perform(get("/accounts"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("selectedAsOfDate", SEP_30))
                .andExpect(model().attributeExists("snapshotDates"))
                .andExpect(content().string(containsString("snapshot-date-select")));

        then(snapshotAwareGetAllAccountsUseCase).should().getAllAccounts(any(AccountSortCriteria.class), eq(SEP_30));
        then(snapshotAwareGetAllAccountsUseCase).should(never()).getAllAccounts(any(AccountSortCriteria.class));
    }

    // C-3: ?asOfDate=2026-08-31; dates [2026-09-30, 2026-08-31] → snapshot-aware getAllAccounts called with AUG_31
    @Test
    @WithMockUser
    void getAccounts_withAsOfDateParam_callsSnapshotAwareGetAllForSelectedDate() throws Exception {
        given(getSnapshotDatesUseCase.getSnapshotDates()).willReturn(List.of(SEP_30, AUG_31));
        given(snapshotAwareGetAllAccountsUseCase.getAllAccounts(any(AccountSortCriteria.class), eq(AUG_31)))
                .willReturn(List.of(CHASE));

        mockMvc.perform(get("/accounts").param("asOfDate", "2026-08-31"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("selectedAsOfDate", AUG_31))
                .andExpect(content().string(containsString("snapshot-date-select")));

        then(snapshotAwareGetAllAccountsUseCase).should().getAllAccounts(any(AccountSortCriteria.class), eq(AUG_31));
        then(snapshotAwareGetAllAccountsUseCase).should(never()).getAllAccounts(any(AccountSortCriteria.class));
    }

    // C-4: ?asOfDate=invalid; dates [2026-09-30] → falls back to SEP_30, no error
    @Test
    @WithMockUser
    void getAccounts_invalidAsOfDateParam_fallsBackToLatest() throws Exception {
        given(getSnapshotDatesUseCase.getSnapshotDates()).willReturn(List.of(SEP_30));
        given(snapshotAwareGetAllAccountsUseCase.getAllAccounts(any(AccountSortCriteria.class), eq(SEP_30)))
                .willReturn(List.of(CHASE));

        mockMvc.perform(get("/accounts").param("asOfDate", "invalid"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("selectedAsOfDate", SEP_30));

        then(snapshotAwareGetAllAccountsUseCase).should().getAllAccounts(any(AccountSortCriteria.class), eq(SEP_30));
    }

    // C-5: ?asOfDate=9999-12-31; dates [2026-09-30] (not in list) → falls back to SEP_30
    @Test
    @WithMockUser
    void getAccounts_asOfDateNotInSnapshotList_fallsBackToLatest() throws Exception {
        given(getSnapshotDatesUseCase.getSnapshotDates()).willReturn(List.of(SEP_30));
        given(snapshotAwareGetAllAccountsUseCase.getAllAccounts(any(AccountSortCriteria.class), eq(SEP_30)))
                .willReturn(List.of(CHASE));

        mockMvc.perform(get("/accounts").param("asOfDate", "9999-12-31"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("selectedAsOfDate", SEP_30));

        then(snapshotAwareGetAllAccountsUseCase).should().getAllAccounts(any(AccountSortCriteria.class), eq(SEP_30));
    }

    // C-6: importSuccess=true&importCount=3&asOfDate=2026-09-30 → importSuccess=true; importCount=3; import-success-banner rendered
    @Test
    @WithMockUser
    void getAccounts_importSuccessParams_rendersImportSuccessBanner() throws Exception {
        given(getSnapshotDatesUseCase.getSnapshotDates()).willReturn(List.of(SEP_30));
        given(snapshotAwareGetAllAccountsUseCase.getAllAccounts(any(AccountSortCriteria.class), eq(SEP_30)))
                .willReturn(List.of(CHASE));

        mockMvc.perform(get("/accounts")
                        .param("importSuccess", "true")
                        .param("importCount", "3")
                        .param("asOfDate", "2026-09-30"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("importSuccess", true))
                .andExpect(model().attribute("importCount", 3))
                .andExpect(model().attribute("selectedAsOfDate", SEP_30))
                .andExpect(content().string(containsString("import-success-banner")));
    }

    // C-7: POST /accounts/import success; ImportResult(3, 2026-09-30) →
    //      redirect to /accounts?asOfDate=2026-09-30&importSuccess=true&importCount=3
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

    // C-8: POST /accounts/import throws AccountImportException("All rows must share the same asOfDate")
    //      → importError present; accounts present (empty list); no redirect
    @Test
    @WithMockUser
    void importAccounts_mixedDateException_rendersImportErrorWithAccounts() throws Exception {
        given(importAccountsUseCase.importAccounts(any()))
                .willThrow(new AccountImportException("All rows must share the same asOfDate"));
        given(snapshotAwareGetAllAccountsUseCase.getAllAccounts(any(AccountSortCriteria.class))).willReturn(List.of());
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

    // C-9: sort links include &asOfDate= when selectedAsOfDate is active (AC-10)
    @Test
    @WithMockUser
    void getAccounts_withActiveSnapshot_sortLinksPreserveAsOfDateParam() throws Exception {
        given(getSnapshotDatesUseCase.getSnapshotDates()).willReturn(List.of(AUG_31));
        given(snapshotAwareGetAllAccountsUseCase.getAllAccounts(any(AccountSortCriteria.class), eq(AUG_31)))
                .willReturn(List.of(CHASE));

        mockMvc.perform(get("/accounts").param("asOfDate", "2026-08-31"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("asOfDate=2026-08-31")));
    }

    // C-10: filter params + snapshot date → snapshot-aware filterAccounts called with selectedDate; single-arg never called
    @Test
    @WithMockUser
    void getAccounts_withFiltersAndSnapshot_callsSnapshotAwareFilterOverload() throws Exception {
        given(getSnapshotDatesUseCase.getSnapshotDates()).willReturn(List.of(SEP_30));
        given(snapshotAwareFilterAccountsUseCase.filterAccounts(any(AccountFilterCriteria.class), eq(SEP_30)))
                .willReturn(List.of(CHASE));

        mockMvc.perform(get("/accounts")
                        .param("bankName", "Chase")
                        .param("asOfDate", "2026-09-30"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("accounts", hasSize(1)));

        then(snapshotAwareFilterAccountsUseCase).should().filterAccounts(any(AccountFilterCriteria.class), eq(SEP_30));
        then(snapshotAwareFilterAccountsUseCase).should(never()).filterAccounts(any(AccountFilterCriteria.class));
    }
}
