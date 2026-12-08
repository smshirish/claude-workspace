package com.finance.app.infrastructure.adapter.out.persistence;

import com.finance.app.domain.exception.IbkrImportException;
import com.finance.app.domain.model.CurrencyPair;
import com.finance.app.domain.model.IbkrFxRate;
import com.finance.app.domain.port.out.IbkrFxRateRepository;
import com.opencsv.CSVReader;
import com.opencsv.CSVWriter;
import com.opencsv.exceptions.CsvException;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.List;

public class CsvFileIbkrFxRateRepository implements IbkrFxRateRepository {

    private static final String[] HEADER = {"pair", "date", "rate"};

    private final Path file;

    public CsvFileIbkrFxRateRepository(Path file) {
        this.file = file;
    }

    @Override
    public List<IbkrFxRate> findAll() {
        if (!Files.exists(file)) return List.of();
        try (var reader = new CSVReader(Files.newBufferedReader(file))) {
            return reader.readAll().stream()
                    .skip(1)
                    .filter(r -> r.length >= HEADER.length)
                    .map(CsvFileIbkrFxRateRepository::parse)
                    .toList();
        } catch (IOException | CsvException e) {
            throw new IbkrImportException("Failed to read FX rates file: " + file, e);
        }
    }

    @Override
    public void replaceAll(List<IbkrFxRate> rates) {
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) Files.createDirectories(parent);
            try (var writer = new CSVWriter(Files.newBufferedWriter(tmp))) {
                writer.writeNext(HEADER);
                for (IbkrFxRate r : rates) {
                    writer.writeNext(new String[]{r.pair(), r.date().toString(), r.rate().toPlainString()});
                }
            }
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            try { Files.deleteIfExists(tmp); } catch (IOException ignored) { }
            throw new IbkrImportException("Failed to write FX rates file: " + file, e);
        }
    }

    private static IbkrFxRate parse(String[] r) {
        CurrencyPair pair = CurrencyPair.parse(r[0]);
        return new IbkrFxRate(pair.from(), pair.to(), LocalDate.parse(r[1]), new BigDecimal(r[2]));
    }
}
