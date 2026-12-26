package com.finance.app.infrastructure.adapter.out.persistence;

import com.finance.app.domain.exception.IbkrImportException;
import com.finance.app.domain.model.IbkrTrade;
import com.finance.app.domain.port.out.TradeRepository;
import com.opencsv.CSVReader;
import com.opencsv.CSVWriter;
import com.opencsv.exceptions.CsvException;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.List;

public class CsvFileTradeRepository implements TradeRepository {

    private static final String[] HEADER = {"symbol", "dateTime", "quantity", "tradePrice", "proceeds",
            "commission", "realisedPnl", "currency", "tradeId", "importedAt"};
    private static final String[] IMPORT_HEADER = {"symbol","dateTime","quantity","tradePrice","proceeds","commission","realisedPnl","currency"};

    private final Path file;

    public CsvFileTradeRepository(Path file) {
        this.file = file;
    }

    @Override
    public void replaceAll(List<IbkrTrade> trades) {
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) Files.createDirectories(parent);
            try (var writer = new CSVWriter(Files.newBufferedWriter(tmp))) {
                writer.writeNext(HEADER);
                for (IbkrTrade t : trades) {
                    writer.writeNext(new String[]{
                            t.symbol(), t.dateTime().toString(),
                            t.quantity().toPlainString(), t.tradePrice().toPlainString(),
                            t.proceeds().toPlainString(), t.commission().toPlainString(),
                            t.realisedPnl().toPlainString(), t.currency(),
                            t.tradeId() == null ? "" : t.tradeId(),
                            t.importedAt() == null ? "" : t.importedAt().toString()
                    });
                }
            }
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            try { Files.deleteIfExists(tmp); } catch (IOException ignored) { }
            throw new IbkrImportException("Failed to write trades file: " + file, e);
        }
    }

    @Override
    public List<IbkrTrade> findAll() {
        if (!Files.exists(file)) return List.of();
        try (var reader = new CSVReader(Files.newBufferedReader(file))) {
            return reader.readAll().stream()
                    .skip(1)
                    .filter(r -> r.length > 1)
                    .map(CsvFileTradeRepository::parse)
                    .toList();
        } catch (IOException | CsvException e) {
            throw new IbkrImportException("Failed to read trades file: " + file, e);
        }
    }

    @Override
    public void saveImportTrades(String importId, List<IbkrTrade> trades) {
        Path path = file.resolveSibling("ibkr-trades-" + importId + ".csv");
        try {
            Path parent = path.toAbsolutePath().getParent();
            if (parent != null) Files.createDirectories(parent);
            try (var writer = new CSVWriter(Files.newBufferedWriter(path))) {
                writer.writeNext(IMPORT_HEADER);
                for (IbkrTrade t : trades) {
                    writer.writeNext(new String[]{
                            t.symbol(), t.dateTime().toString(),
                            t.quantity().toPlainString(), t.tradePrice().toPlainString(),
                            t.proceeds().toPlainString(), t.commission().toPlainString(),
                            t.realisedPnl().toPlainString(), t.currency()
                    });
                }
            }
        } catch (IOException e) {
            throw new IbkrImportException("Failed to write import trades file: " + path, e);
        }
    }

    private static IbkrTrade parse(String[] p) {
        String tradeId = p.length > 8 && !p[8].isEmpty() ? p[8] : null;
        return new IbkrTrade(p[0], LocalDateTime.parse(p[1]),
                new BigDecimal(p[2]), new BigDecimal(p[3]), new BigDecimal(p[4]),
                new BigDecimal(p[5]), new BigDecimal(p[6]), p[7], tradeId,
                p.length > 9 && !p[9].isEmpty() ? LocalDateTime.parse(p[9]) : null);
    }
}
