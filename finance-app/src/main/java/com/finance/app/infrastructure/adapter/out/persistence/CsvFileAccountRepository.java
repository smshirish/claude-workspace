package com.finance.app.infrastructure.adapter.out.persistence;

import com.finance.app.domain.exception.AccountImportException;
import com.finance.app.domain.model.AccountId;
import com.finance.app.domain.model.AccountType;
import com.finance.app.domain.model.BankAccount;
import com.finance.app.domain.model.ImportRecord;
import com.finance.app.domain.port.out.SnapshotAwareAccountRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@Repository
public class CsvFileAccountRepository implements SnapshotAwareAccountRepository {

    private static final String HEADER = "accountId,bankName,accountNumber,accountType,balance,currency,importedAt,asOfDate";

    private final Path filePath;

    public CsvFileAccountRepository(@Value("${finance.storage.accounts-file}") String filePath) {
        this.filePath = Path.of(filePath);
    }

    @Override
    public void saveAll(List<BankAccount> accounts) {
        writeLines(filePath, accounts);
    }

    @Override
    public List<BankAccount> findAll() {
        return readLines(filePath);
    }

    @Override
    public void deleteAll() {
        try {
            if (!Files.exists(filePath)) return;
            Files.createDirectories(filePath.getParent());
            Files.write(filePath, List.of(HEADER));
        } catch (IOException e) {
            throw new AccountImportException("Failed to delete accounts in file: " + filePath, e);
        }
    }

    @Override
    public void saveSnapshot(List<BankAccount> accounts, LocalDate asOfDate) {
        Path snapshotPath = snapshotPath(asOfDate);
        writeLines(snapshotPath, accounts);
    }

    @Override
    public List<BankAccount> findByAsOfDate(LocalDate asOfDate) {
        Path snapshotPath = snapshotPath(asOfDate);
        if (!Files.exists(snapshotPath)) return Collections.emptyList();
        return readLines(snapshotPath);
    }

    @Override
    public List<BankAccount> findLatestPerAccount() {
        List<LocalDate> dates = findAllAsOfDates();
        if (dates.isEmpty()) return List.of();
        Map<String, BankAccount> latestByAccountNumber = new java.util.LinkedHashMap<>();
        for (LocalDate date : dates) {
            for (BankAccount account : findByAsOfDate(date)) {
                latestByAccountNumber.putIfAbsent(account.accountNumber(), account);
            }
        }
        return List.copyOf(latestByAccountNumber.values());
    }

    @Override
    public List<LocalDate> findAllAsOfDates() {
        Path dir = filePath.getParent();
        if (dir == null || !Files.exists(dir)) return Collections.emptyList();
        try (var stream = Files.list(dir)) {
            List<LocalDate> dates = new ArrayList<>();
            stream.map(p -> p.getFileName().toString())
                    .filter(name -> name.startsWith("accounts_") && name.endsWith(".csv"))
                    .forEach(name -> {
                        String datePart = name.substring("accounts_".length(), name.length() - ".csv".length());
                        try {
                            dates.add(LocalDate.parse(datePart));
                        } catch (Exception ignored) {
                        }
                    });
            dates.sort(Collections.reverseOrder());
            return dates;
        } catch (IOException e) {
            throw new AccountImportException("Failed to list snapshot files in: " + dir, e);
        }
    }

    private Path snapshotPath(LocalDate asOfDate) {
        return filePath.getParent().resolve("accounts_" + asOfDate + ".csv");
    }

    private void writeLines(Path path, List<BankAccount> accounts) {
        try {
            Files.createDirectories(path.getParent());
            var lines = new ArrayList<String>();
            lines.add(HEADER);
            accounts.stream().map(this::formatLine).forEach(lines::add);
            Files.write(path, lines);
        } catch (IOException e) {
            throw new AccountImportException("Failed to write accounts file: " + path, e);
        }
    }

    private List<BankAccount> readLines(Path path) {
        if (!Files.exists(path)) return List.of();
        try {
            return Files.readAllLines(path).stream()
                    .filter(line -> !line.startsWith("accountId") && !line.isBlank())
                    .map(this::parseLine)
                    .toList();
        } catch (IOException e) {
            throw new AccountImportException("Failed to read accounts file: " + path, e);
        }
    }

    private BankAccount parseLine(String line) {
        var p = line.split(",", 8);
        LocalDate asOfDate = null;
        if (p.length >= 8 && !p[7].isBlank()) {
            asOfDate = LocalDate.parse(p[7]);
        }
        return new BankAccount(
                AccountId.of(p[0]),
                p[1],
                p[2],
                AccountType.valueOf(p[3]),
                new BigDecimal(p[4]),
                p[5],
                LocalDateTime.parse(p[6]),
                asOfDate
        );
    }

    private String formatLine(BankAccount a) {
        return String.join(",",
                a.accountId().toString(),
                a.bankName(),
                a.accountNumber(),
                a.accountType().name(),
                a.balance().toPlainString(),
                a.currency(),
                a.importedAt().toString(),
                a.asOfDate() != null ? a.asOfDate().toString() : ""
        );
    }

    @Override
    public void saveSnapshot(List<BankAccount> accounts, LocalDate asOfDate, LocalDateTime importedAt) {
        throw new UnsupportedOperationException("not implemented");
    }

    @Override
    public List<ImportRecord> findAllImports() {
        throw new UnsupportedOperationException("not implemented");
    }

    @Override
    public List<BankAccount> findByImportId(String importId) {
        throw new UnsupportedOperationException("not implemented");
    }
}
