package com.finance.app.infrastructure.adapter.out.persistence;

import com.finance.app.domain.exception.IbkrImportException;
import com.finance.app.domain.model.IbkrPosition;
import com.finance.app.domain.model.IbkrSnapshot;
import com.finance.app.domain.model.IbkrTrade;
import com.finance.app.domain.model.ImportRecord;
import com.finance.app.domain.model.ImportSelection;
import com.finance.app.domain.port.out.IbkrSnapshotRepository;
import com.opencsv.CSVReader;
import com.opencsv.CSVWriter;
import com.opencsv.exceptions.CsvException;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

public class CsvFileIbkrSnapshotRepository implements IbkrSnapshotRepository {

    private static final String[] POSITIONS_HEADER = {"symbol","description","assetClass","currency","quantity","costBasis","markPrice","positionValue","unrealisedPnl","reportDate"};
    private static final String[] TRADES_HEADER = {"symbol","dateTime","quantity","tradePrice","proceeds","commission","realisedPnl","currency"};

    private static final String POSITIONS_PREFIX = "ibkr-positions-";
    private static final String TRADES_PREFIX = "ibkr-trades-";

    private final Path dataDir;

    public CsvFileIbkrSnapshotRepository(Path dataDir) {
        this.dataDir = dataDir;
    }

    @Override
    public void save(IbkrSnapshot snapshot) {
        try {
            Files.createDirectories(dataDir);
            String date = snapshot.reportDate().toString();
            writePositions(dataDir.resolve("ibkr-positions-" + date + ".csv"), snapshot.positions());
            writeTrades(dataDir.resolve("ibkr-trades-" + date + ".csv"), snapshot.trades());
        } catch (IOException e) {
            throw new IbkrImportException("Failed to save IBKR snapshot", e);
        }
    }

    @Override
    public Optional<IbkrSnapshot> findLatest() {
        return ImportSelection.defaultOf(findAllImports()).map(r -> loadImport(r.id(), r.date()));
    }

    @Override
    public List<LocalDate> findAllReportDates() {
        return findAllImports().stream().map(ImportRecord::date).distinct()
                .sorted(Collections.reverseOrder()).toList();
    }

    private void writePositions(Path path, List<IbkrPosition> positions) throws IOException {
        try (var writer = new CSVWriter(Files.newBufferedWriter(path))) {
            writer.writeNext(POSITIONS_HEADER);
            for (IbkrPosition p : positions) {
                writer.writeNext(new String[]{
                        p.symbol(), p.description(), p.assetClass(), p.currency(),
                        p.quantity().toPlainString(), p.costBasis().toPlainString(),
                        p.markPrice().toPlainString(), p.positionValue().toPlainString(),
                        p.unrealisedPnl().toPlainString(), p.reportDate().toString()
                });
            }
        }
    }

    private void writeTrades(Path path, List<IbkrTrade> trades) throws IOException {
        try (var writer = new CSVWriter(Files.newBufferedWriter(path))) {
            writer.writeNext(TRADES_HEADER);
            for (IbkrTrade t : trades) {
                writer.writeNext(new String[]{
                        t.symbol(), t.dateTime().toString(),
                        t.quantity().toPlainString(), t.tradePrice().toPlainString(),
                        t.proceeds().toPlainString(), t.commission().toPlainString(),
                        t.realisedPnl().toPlainString(), t.currency()
                });
            }
        }
    }

    private List<IbkrPosition> readPositions(Path path, LocalDate date) {
        if (!Files.exists(path)) return List.of();
        try (var reader = new CSVReader(Files.newBufferedReader(path))) {
            List<String[]> rows = reader.readAll();
            return rows.stream()
                    .skip(1)
                    .filter(r -> r.length > 0 && !"symbol".equals(r[0]))
                    .map(r -> parsePosition(r, date))
                    .toList();
        } catch (IOException | CsvException e) {
            throw new IbkrImportException("Failed to read IBKR positions file: " + path, e);
        }
    }

    private IbkrPosition parsePosition(String[] p, LocalDate fallbackDate) {
        LocalDate reportDate = p.length >= 10 && !p[9].isBlank()
                ? LocalDate.parse(p[9]) : fallbackDate;
        return new IbkrPosition(p[0], p[1], p[2], p[3],
                new BigDecimal(p[4]), new BigDecimal(p[5]), new BigDecimal(p[6]),
                new BigDecimal(p[7]), new BigDecimal(p[8]), reportDate);
    }

    private List<IbkrTrade> readTrades(Path path) {
        if (!Files.exists(path)) return List.of();
        try (var reader = new CSVReader(Files.newBufferedReader(path))) {
            List<String[]> rows = reader.readAll();
            return rows.stream()
                    .skip(1)
                    .filter(r -> r.length > 0 && !"symbol".equals(r[0]))
                    .map(this::parseTrade)
                    .toList();
        } catch (IOException | CsvException e) {
            throw new IbkrImportException("Failed to read IBKR trades file: " + path, e);
        }
    }

    private IbkrTrade parseTrade(String[] p) {
        return new IbkrTrade(p[0], LocalDateTime.parse(p[1]),
                new BigDecimal(p[2]), new BigDecimal(p[3]),
                new BigDecimal(p[4]), new BigDecimal(p[5]),
                new BigDecimal(p[6]), p[7]);
    }

    @Override
    public void save(IbkrSnapshot snapshot, LocalDateTime importedAt) {
        try {
            Files.createDirectories(dataDir);
            String id = ImportFileNames.newId(dataDir, snapshot.reportDate(), importedAt,
                    POSITIONS_PREFIX, TRADES_PREFIX);
            writePositions(dataDir.resolve(POSITIONS_PREFIX + id + ".csv"), snapshot.positions());
            writeTrades(dataDir.resolve(TRADES_PREFIX + id + ".csv"), snapshot.trades());
        } catch (IOException e) {
            throw new IbkrImportException("Failed to save IBKR snapshot", e);
        }
    }

    @Override
    public List<ImportRecord> findAllImports() {
        if (!Files.exists(dataDir)) return Collections.emptyList();
        try (var stream = Files.list(dataDir)) {
            List<ImportRecord> records = new ArrayList<>();
            stream.forEach(p -> ImportFileNames.parse(p.getFileName().toString(), POSITIONS_PREFIX)
                    .ifPresent(parsed -> records.add(new ImportRecord(parsed.id(), parsed.date(), parsed.stamp()))));
            return ImportSelection.order(records);
        } catch (IOException e) {
            throw new IbkrImportException("Failed to list IBKR snapshot files in: " + dataDir, e);
        }
    }

    @Override
    public Optional<IbkrSnapshot> findByImportId(String importId) {
        if (importId == null) return Optional.empty();
        return findAllImports().stream()
                .filter(r -> r.id().equals(importId))
                .findFirst()
                .map(r -> loadImport(r.id(), r.date()));
    }

    private IbkrSnapshot loadImport(String id, LocalDate date) {
        List<IbkrPosition> positions = readPositions(dataDir.resolve(POSITIONS_PREFIX + id + ".csv"), date);
        List<IbkrTrade> trades = readTrades(dataDir.resolve(TRADES_PREFIX + id + ".csv"));
        return new IbkrSnapshot(date, positions, trades);
    }
}
