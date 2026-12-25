package com.finance.app.infrastructure.adapter.in.web;

import com.finance.app.domain.model.AccountFilterCriteria;
import com.finance.app.domain.model.AccountSortCriteria;
import com.finance.app.domain.model.AccountSortField;
import com.finance.app.domain.model.BankAccount;
import com.finance.app.domain.model.ImportRecord;
import com.finance.app.domain.model.ImportSelection;
import com.finance.app.domain.model.SortDirection;
import com.finance.app.domain.port.in.GetAccountImportsUseCase;
import com.finance.app.domain.port.in.SnapshotAwareFilterAccountsUseCase;
import com.finance.app.domain.port.in.SnapshotAwareGetAllAccountsUseCase;
import com.finance.app.domain.port.out.AccountIdResolver;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/accounts")
public class AccountController {

    private static final Map<String, AccountSortField> SORT_FIELD_MAP = Map.of(
            "bankName",    AccountSortField.BANK_NAME,
            "balance",     AccountSortField.BALANCE,
            "accountType", AccountSortField.ACCOUNT_TYPE
    );

    private final SnapshotAwareGetAllAccountsUseCase getAllAccountsUseCase;
    private final SnapshotAwareFilterAccountsUseCase filterAccountsUseCase;
    private final GetAccountImportsUseCase getAccountImportsUseCase;
    private final AccountIdResolver accountIdResolver;

    public AccountController(SnapshotAwareGetAllAccountsUseCase getAllAccountsUseCase,
                             SnapshotAwareFilterAccountsUseCase filterAccountsUseCase,
                             GetAccountImportsUseCase getAccountImportsUseCase,
                             AccountIdResolver accountIdResolver) {
        this.getAllAccountsUseCase = getAllAccountsUseCase;
        this.filterAccountsUseCase = filterAccountsUseCase;
        this.getAccountImportsUseCase = getAccountImportsUseCase;
        this.accountIdResolver = accountIdResolver;
    }

    @GetMapping
    public String showAccounts(
            @RequestParam(required = false) String sortField,
            @RequestParam(required = false) String sortDir,
            @RequestParam(required = false, defaultValue = "") String bankName,
            @RequestParam(required = false, defaultValue = "") String accountNumber,
            @RequestParam(required = false, defaultValue = "") String accountType,
            @RequestParam(required = false) String asOfDate,
            @RequestParam(required = false) String importId,
            @RequestParam(required = false) Boolean importSuccess,
            @RequestParam(required = false, defaultValue = "0") int importCount,
            Model model) {

        AccountSortField field = sortField != null ? SORT_FIELD_MAP.get(sortField) : null;
        AccountSortCriteria criteria;
        String activeField;
        String activeDir;
        if (field != null) {
            SortDirection direction = "desc".equalsIgnoreCase(sortDir) ? SortDirection.DESC : SortDirection.ASC;
            criteria = new AccountSortCriteria(field, direction);
            activeField = sortField;
            activeDir = direction == SortDirection.DESC ? "desc" : "asc";
        } else {
            criteria = AccountSortCriteria.DEFAULT;
            activeField = "balance";
            activeDir = "asc";
        }

        List<ImportRecord> imports = getAccountImportsUseCase.getAccountImports();
        ImportRecord selected = ImportSelection.resolve(imports, importId, parseDate(asOfDate)).selected();
        List<LocalDate> snapshotDates = imports.stream().map(ImportRecord::date).distinct()
                .sorted(Comparator.reverseOrder()).toList();

        List<BankAccount> accounts;
        if (selected == null) {
            accounts = Collections.emptyList();   // no snapshots imported yet
        } else if (!bankName.isBlank() || !accountNumber.isBlank() || !accountType.isBlank()) {
            accounts = sortAccounts(
                    filterAccountsUseCase.filterAccountsForImport(
                            new AccountFilterCriteria(bankName, accountNumber, accountType), selected.id()),
                    criteria);
        } else {
            accounts = getAllAccountsUseCase.getAllAccountsForImport(criteria, selected.id());
        }

        BigDecimal totalBalance = accounts.stream()
                .map(BankAccount::balance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        String clearFilterUrl = "/accounts?sortField=" + activeField + "&sortDir=" + activeDir;
        if (selected != null) {
            clearFilterUrl += "&importId=" + selected.id();
        }

        model.addAttribute("accounts", resolveIds(accounts));
        model.addAttribute("totalBalance", totalBalance);
        model.addAttribute("activeSortField", activeField);
        model.addAttribute("activeSortDir", activeDir);
        model.addAttribute("filterBankName", bankName);
        model.addAttribute("filterAccountNumber", accountNumber);
        model.addAttribute("filterAccountType", accountType);
        model.addAttribute("clearFilterUrl", clearFilterUrl);
        model.addAttribute("snapshotDates", snapshotDates);
        model.addAttribute("accountImports", imports);
        if (selected != null) {
            model.addAttribute("selectedImportId", selected.id());
            model.addAttribute("selectedImport", selected);
            model.addAttribute("selectedAsOfDate", selected.date());
        }
        if (Boolean.TRUE.equals(importSuccess)) {
            model.addAttribute("importSuccess", true);
            model.addAttribute("importCount", importCount);
        }

        return "accounts";
    }

    private static LocalDate parseDate(String value) {
        if (value == null) return null;
        try {
            return LocalDate.parse(value);
        } catch (Exception e) {
            return null;
        }
    }

    private List<BankAccount> resolveIds(List<BankAccount> accounts) {
        return accounts.stream()
                .map(a -> a.withResolvedAccountNumber(accountIdResolver.resolve(a.accountNumber())))
                .toList();
    }

    private static List<BankAccount> sortAccounts(List<BankAccount> accounts, AccountSortCriteria criteria) {
        Comparator<BankAccount> comparator = switch (criteria.field()) {
            case BANK_NAME    -> Comparator.comparing(BankAccount::bankName);
            case BALANCE      -> Comparator.comparing(BankAccount::balance);
            case ACCOUNT_TYPE -> Comparator.comparing(a -> a.accountType().name());
        };
        if (criteria.direction() == SortDirection.DESC) {
            comparator = comparator.reversed();
        }
        return accounts.stream().sorted(comparator).toList();
    }

}
