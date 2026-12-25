package com.finance.app.infrastructure.adapter.in.web;

import com.finance.app.domain.model.AccountFilterCriteria;
import com.finance.app.domain.model.AccountSortCriteria;
import com.finance.app.domain.model.AccountType;
import com.finance.app.domain.model.BankAccount;
import com.finance.app.domain.model.ImportRecord;
import com.finance.app.domain.port.in.GetAccountImportsUseCase;
import com.finance.app.domain.port.in.SnapshotAwareFilterAccountsUseCase;
import com.finance.app.domain.port.in.SnapshotAwareGetAllAccountsUseCase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** ImportedAtSnapshots (#34): accounts page selects an import (id), asOfDate stays as fallback. */
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser
class AccountControllerSnapshotTest {

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void configureStorageFiles(DynamicPropertyRegistry registry) {
        registry.add("finance.storage.users-file", () -> tempDir.resolve("users.csv").toString());
        registry.add("finance.storage.accounts-file", () -> tempDir.resolve("accounts.csv").toString());
    }

    @Autowired MockMvc mockMvc;

    @MockBean SnapshotAwareGetAllAccountsUseCase getAll;
    @MockBean SnapshotAwareFilterAccountsUseCase filter;
    @MockBean GetAccountImportsUseCase getImports;

    private static final LocalDate AUG_31 = LocalDate.of(2026, 8, 31);
    private static final LocalDate SEP_30 = LocalDate.of(2026, 9, 30);

    private static final ImportRecord SEP_LATE = new ImportRecord("2026-09-30_20261003T101500000", SEP_30,
            LocalDateTime.of(2026, 10, 3, 10, 15));
    private static final ImportRecord SEP_EARLY = new ImportRecord("2026-09-30_20261001T080000000", SEP_30,
            LocalDateTime.of(2026, 10, 1, 8, 0));
    private static final ImportRecord AUG_LEGACY = new ImportRecord("2026-08-31", AUG_31,
            LocalDateTime.of(2026, 9, 1, 9, 30));

    private static final BankAccount CHASE = BankAccount.create(
            "Chase", "000111222", AccountType.SAVINGS, new BigDecimal("500.00"), "USD");
    private static final BankAccount ALLY = BankAccount.create(
            "Ally", "666777888", AccountType.SAVINGS, new BigDecimal("800.00"), "USD");

    private void givenImports(ImportRecord... records) {
        given(getImports.getAccountImports()).willReturn(List.of(records));
    }

    // AS1: no imports → empty accounts, no loads, no selector
    @Test
    void noImports_emptyAccounts_noSelector_noLoads() throws Exception {
        given(getImports.getAccountImports()).willReturn(Collections.emptyList());

        mockMvc.perform(get("/accounts"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("accounts", Collections.emptyList()))
                .andExpect(content().string(not(containsString("snapshot-date-select"))))
                .andExpect(content().string(not(containsString("accounts-imported-at"))));

        then(getAll).should(never()).getAllAccountsForImport(any(AccountSortCriteria.class), any());
        then(filter).should(never()).filterAccountsForImport(any(AccountFilterCriteria.class), any());
    }

    // AS2: default = newest import; selector lists every import with imported-at and as-of date
    @Test
    void defaultSelection_isNewestImport_andSelectorListsAllImports() throws Exception {
        givenImports(SEP_LATE, SEP_EARLY, AUG_LEGACY);
        given(getAll.getAllAccountsForImport(any(AccountSortCriteria.class), eq(SEP_LATE.id())))
                .willReturn(List.of(CHASE, ALLY));

        mockMvc.perform(get("/accounts"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("selectedImportId", SEP_LATE.id()))
                .andExpect(model().attribute("selectedAsOfDate", SEP_30))
                .andExpect(model().attributeExists("accountImports"))
                .andExpect(content().string(containsString("snapshot-date-select")))
                .andExpect(content().string(containsString("snapshot-import-option-" + SEP_LATE.id())))
                .andExpect(content().string(containsString("snapshot-import-option-" + SEP_EARLY.id())))
                .andExpect(content().string(containsString("snapshot-import-option-" + AUG_LEGACY.id())))
                .andExpect(content().string(containsString("Imported 03.10.2026 10:15")))
                .andExpect(content().string(containsString("as of 30.09.2026")))
                .andExpect(content().string(containsString("Imported 01.09.2026 09:30")));

        then(getAll).should().getAllAccountsForImport(any(AccountSortCriteria.class), eq(SEP_LATE.id()));
    }

    // AS3: displays the imported-at of the selected import
    @Test
    void selectedImport_showsImportedAtLine() throws Exception {
        givenImports(SEP_LATE, SEP_EARLY);
        given(getAll.getAllAccountsForImport(any(AccountSortCriteria.class), eq(SEP_EARLY.id())))
                .willReturn(List.of(CHASE));

        String html = mockMvc.perform(get("/accounts").param("importId", SEP_EARLY.id()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("selectedImportId", SEP_EARLY.id()))
                .andReturn().getResponse().getContentAsString();

        org.assertj.core.api.Assertions.assertThat(html).contains("accounts-imported-at")
                .contains("Imported: 01.10.2026 08:00");
    }

    // AS4: ?importId picks an earlier import of the same date
    @Test
    void importIdParam_selectsThatImport() throws Exception {
        givenImports(SEP_LATE, SEP_EARLY, AUG_LEGACY);
        given(getAll.getAllAccountsForImport(any(AccountSortCriteria.class), eq(AUG_LEGACY.id())))
                .willReturn(List.of(CHASE));

        mockMvc.perform(get("/accounts").param("importId", AUG_LEGACY.id()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("selectedAsOfDate", AUG_31));

        then(getAll).should().getAllAccountsForImport(any(AccountSortCriteria.class), eq(AUG_LEGACY.id()));
    }

    // AS5: legacy ?asOfDate= link still works → newest import of that date
    @Test
    void asOfDateParam_fallsBackToNewestImportOfThatDate() throws Exception {
        givenImports(SEP_LATE, SEP_EARLY, AUG_LEGACY);
        given(getAll.getAllAccountsForImport(any(AccountSortCriteria.class), eq(AUG_LEGACY.id())))
                .willReturn(List.of(CHASE));

        mockMvc.perform(get("/accounts").param("asOfDate", "2026-08-31"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("selectedImportId", AUG_LEGACY.id()));

        then(getAll).should().getAllAccountsForImport(any(AccountSortCriteria.class), eq(AUG_LEGACY.id()));
    }

    // AS6: unknown / malformed importId and asOfDate → default, HTTP 200
    @Test
    void bogusParams_fallBackToDefault() throws Exception {
        givenImports(SEP_LATE, AUG_LEGACY);
        given(getAll.getAllAccountsForImport(any(AccountSortCriteria.class), eq(SEP_LATE.id())))
                .willReturn(List.of(CHASE));

        for (String[] p : new String[][]{{"importId", "nope"}, {"importId", "../../etc/passwd"},
                {"importId", " "}, {"asOfDate", "invalid"}, {"asOfDate", "9999-12-31"}}) {
            mockMvc.perform(get("/accounts").param(p[0], p[1]))
                    .andExpect(status().isOk())
                    .andExpect(model().attribute("selectedImportId", SEP_LATE.id()));
        }
    }

    // AS7: importId wins over asOfDate
    @Test
    void importId_winsOverAsOfDate() throws Exception {
        givenImports(SEP_LATE, AUG_LEGACY);
        given(getAll.getAllAccountsForImport(any(AccountSortCriteria.class), eq(AUG_LEGACY.id())))
                .willReturn(List.of(CHASE));

        mockMvc.perform(get("/accounts").param("importId", AUG_LEGACY.id()).param("asOfDate", "2026-09-30"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("selectedImportId", AUG_LEGACY.id()));
    }

    // AS8: import success banner kept
    @Test
    void importSuccessParams_rendersBanner() throws Exception {
        givenImports(SEP_LATE);
        given(getAll.getAllAccountsForImport(any(AccountSortCriteria.class), eq(SEP_LATE.id())))
                .willReturn(List.of(CHASE));

        mockMvc.perform(get("/accounts").param("importSuccess", "true").param("importCount", "3"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("importSuccess", true))
                .andExpect(model().attribute("importCount", 3))
                .andExpect(content().string(containsString("import-success-banner")));
    }

    // AS9: sort links carry importId
    @Test
    void sortLinks_carryImportId() throws Exception {
        givenImports(SEP_LATE, SEP_EARLY);
        given(getAll.getAllAccountsForImport(any(AccountSortCriteria.class), eq(SEP_EARLY.id())))
                .willReturn(List.of(CHASE));

        mockMvc.perform(get("/accounts").param("importId", SEP_EARLY.id()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("importId=" + SEP_EARLY.id())));
    }

    // AS10: filter uses the import-aware overload; clear-filter URL carries importId
    @Test
    void filter_usesImportAwareOverload_andClearUrlCarriesImportId() throws Exception {
        givenImports(SEP_LATE, SEP_EARLY);
        given(filter.filterAccountsForImport(any(AccountFilterCriteria.class), eq(SEP_EARLY.id())))
                .willReturn(List.of(CHASE));

        mockMvc.perform(get("/accounts").param("bankName", "Chase").param("importId", SEP_EARLY.id()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("accounts", hasSize(1)))
                .andExpect(model().attribute("clearFilterUrl", containsString("importId=" + SEP_EARLY.id())));

        then(filter).should().filterAccountsForImport(any(AccountFilterCriteria.class), eq(SEP_EARLY.id()));
    }

    // AS11: selector form keeps sort and filter state as hidden fields
    @Test
    void selectorForm_keepsSortAndFilterAsHiddenFields() throws Exception {
        givenImports(SEP_LATE, SEP_EARLY);
        given(filter.filterAccountsForImport(any(AccountFilterCriteria.class), eq(SEP_LATE.id())))
                .willReturn(List.of(CHASE));

        String html = mockMvc.perform(get("/accounts").param("bankName", "Chase")
                        .param("sortField", "bankName").param("sortDir", "desc"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        int select = html.indexOf("snapshot-date-select");
        String form = html.substring(html.lastIndexOf("<form", select));
        form = form.substring(0, form.indexOf("</form>"));
        org.assertj.core.api.Assertions.assertThat(form)
                .contains("name=\"importId\"")
                .contains("name=\"sortField\"").contains("value=\"bankName\"")
                .contains("name=\"sortDir\"").contains("value=\"desc\"")
                .contains("name=\"bankName\"").contains("value=\"Chase\"");
    }
}
