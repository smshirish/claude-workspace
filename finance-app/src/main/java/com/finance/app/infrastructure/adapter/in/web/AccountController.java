package com.finance.app.infrastructure.adapter.in.web;

import com.finance.app.domain.exception.AccountImportException;
import com.finance.app.domain.exception.CsvRowValidationException;
import com.finance.app.domain.exception.CsvSchemaException;
import com.finance.app.domain.model.AccountFilterCriteria;
import com.finance.app.domain.model.AccountSortCriteria;
import com.finance.app.domain.model.AccountSortField;
import com.finance.app.domain.model.BankAccount;
import com.finance.app.domain.model.SortDirection;
import com.finance.app.domain.port.in.GetSnapshotDatesUseCase;
import com.finance.app.domain.port.in.ImportAccountsUseCase;
import com.finance.app.domain.port.in.ImportAccountsUseCase.ImportAccountsCommand;
import com.finance.app.domain.port.in.ImportResult;
import com.finance.app.domain.port.in.SnapshotAwareFilterAccountsUseCase;
import com.finance.app.domain.port.in.SnapshotAwareGetAllAccountsUseCase;
import com.finance.app.domain.port.out.AccountIdResolver;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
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

    private final ImportAccountsUseCase importAccountsUseCase;
    private final SnapshotAwareGetAllAccountsUseCase getAllAccountsUseCase;
    private final SnapshotAwareFilterAccountsUseCase filterAccountsUseCase;
    private final GetSnapshotDatesUseCase getSnapshotDatesUseCase;
    private final AccountIdResolver accountIdResolver;

    public AccountController(ImportAccountsUseCase importAccountsUseCase,
                             SnapshotAwareGetAllAccountsUseCase getAllAccountsUseCase,
                             SnapshotAwareFilterAccountsUseCase filterAccountsUseCase,
                             GetSnapshotDatesUseCase getSnapshotDatesUseCase,
                             AccountIdResolver accountIdResolver) {
        this.importAccountsUseCase = importAccountsUseCase;
        this.getAllAccountsUseCase = getAllAccountsUseCase;
        this.filterAccountsUseCase = filterAccountsUseCase;
        this.getSnapshotDatesUseCase = getSnapshotDatesUseCase;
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

        List<LocalDate> snapshotDates = getSnapshotDatesUseCase.getSnapshotDates();
        LocalDate selectedDate = resolveSelectedDate(snapshotDates, asOfDate);

        List<BankAccount> accounts;
        if (selectedDate == null) {
            accounts = Collections.emptyList();   // no snapshots imported yet
        } else if (!bankName.isBlank() || !accountNumber.isBlank() || !accountType.isBlank()) {
            accounts = sortAccounts(
                    filterAccountsUseCase.filterAccounts(
                            new AccountFilterCriteria(bankName, accountNumber, accountType), selectedDate),
                    criteria);
        } else {
            accounts = getAllAccountsUseCase.getAllAccounts(criteria, selectedDate);
        }

        BigDecimal totalBalance = accounts.stream()
                .map(BankAccount::balance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        String clearFilterUrl = "/accounts?sortField=" + activeField + "&sortDir=" + activeDir;
        if (selectedDate != null) {
            clearFilterUrl += "&asOfDate=" + selectedDate;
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
        if (selectedDate != null) {
            model.addAttribute("selectedAsOfDate", selectedDate);
        }
        if (Boolean.TRUE.equals(importSuccess)) {
            model.addAttribute("importSuccess", true);
            model.addAttribute("importCount", importCount);
        }

        return "accounts";
    }

    private LocalDate resolveSelectedDate(List<LocalDate> snapshotDates, String asOfDateParam) {
        if (snapshotDates.isEmpty()) return null;
        if (asOfDateParam != null) {
            try {
                LocalDate parsed = LocalDate.parse(asOfDateParam);
                if (snapshotDates.contains(parsed)) return parsed;
            } catch (Exception ignored) {
            }
        }
        return snapshotDates.get(0);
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

    @PostMapping("/import")
    public String importAccounts(@RequestParam("file") MultipartFile file, Model model) {
        try {
            Object result = importAccountsUseCase.importAccounts(
                    new ImportAccountsCommand(file.getInputStream(), file.getOriginalFilename()));
            if (result instanceof ImportResult ir) {
                return "redirect:/accounts?asOfDate=" + ir.asOfDate()
                        + "&importSuccess=true&importCount=" + ir.accountCount();
            }
            return "redirect:/accounts";
        } catch (CsvSchemaException e) {
            model.addAttribute("schemaError", e.getSchemaError());
            populateErrorModel(model);
            return "accounts";
        } catch (CsvRowValidationException e) {
            model.addAttribute("rowErrors", e.getRowErrors());
            populateErrorModel(model);
            return "accounts";
        } catch (AccountImportException e) {
            model.addAttribute("importError", e.getMessage());
            populateErrorModel(model);
            return "accounts";
        } catch (IOException e) {
            model.addAttribute("importError", "Could not read uploaded file.");
            populateErrorModel(model);
            return "accounts";
        }
    }

    private void populateErrorModel(Model model) {
        List<LocalDate> snapshotDates = getSnapshotDatesUseCase.getSnapshotDates();
        model.addAttribute("snapshotDates", snapshotDates);
        if (snapshotDates.isEmpty()) {
            model.addAttribute("accounts", Collections.emptyList());
        } else {
            LocalDate latest = snapshotDates.get(0);
            model.addAttribute("selectedAsOfDate", latest);
            model.addAttribute("accounts",
                    resolveIds(getAllAccountsUseCase.getAllAccounts(AccountSortCriteria.DEFAULT, latest)));
        }
    }
}
