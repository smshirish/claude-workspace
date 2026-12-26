package com.finance.app.infrastructure.adapter.out.persistence;

import com.finance.app.domain.exception.RepositoryException;
import com.finance.app.domain.model.Holding;
import com.finance.app.domain.model.HoldingsImport;
import com.finance.app.domain.model.HoldingsImportRecord;
import com.finance.app.domain.model.ImportSelection;
import com.finance.app.domain.port.out.HoldingsRepository;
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
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** One file per import, named {@code <platform in lower case>-positions-<id>.csv} (ADR-0008, ADR-0009). */
public class CsvFileHoldingsRepository implements HoldingsRepository {

    private static final String[] HEADER = {"symbol","description","assetClass","currency","quantity","costBasis","markPrice","positionValue","unrealisedPnl","reportDate"};
    private static final String INFIX = "-positions-";
    private static final Pattern FILE_NAME = Pattern.compile("^([a-z0-9]+)" + INFIX);
    /** Only such a name survives the lower-case file name and reading it back in upper case. */
    private static final Pattern PLATFORM = Pattern.compile("[A-Z0-9]+");

    private static final Comparator<HoldingsImportRecord> ORDER =
            Comparator.comparing(HoldingsImportRecord::toImportRecord, ImportSelection.ORDER);

    private final Path dataDir;

    public CsvFileHoldingsRepository(Path dataDir) {
        this.dataDir = dataDir;
    }

    @Override
    public String save(HoldingsImport holdingsImport, LocalDateTime importedAt) {
        String platform = holdingsImport.platform();
        if (!PLATFORM.matcher(platform).matches()) {
            throw new IllegalArgumentException("Platform must be upper-case letters and digits: " + platform);
        }
        // Ids are unique across platforms.
        Set<String> prefixes = new TreeSet<>();
        prefixes.add(prefix(platform));
        findAllImports().forEach(r -> prefixes.add(prefix(r.platform())));
        try {
            Files.createDirectories(dataDir);
            String id = ImportFileNames.newId(dataDir, holdingsImport.reportDate(), importedAt,
                    prefixes.toArray(String[]::new));
            write(file(platform, id), holdingsImport.holdings());
            return id;
        } catch (IOException e) {
            throw new RepositoryException("Failed to save holdings import", e);
        }
    }

    @Override
    public List<HoldingsImportRecord> findAllImports() {
        if (!Files.exists(dataDir)) return List.of();
        try (var stream = Files.list(dataDir)) {
            List<HoldingsImportRecord> records = new ArrayList<>();
            stream.forEach(p -> parseFileName(p.getFileName().toString()).ifPresent(records::add));
            records.sort(ORDER);
            return List.copyOf(records);
        } catch (IOException e) {
            throw new RepositoryException("Failed to list holdings files in: " + dataDir, e);
        }
    }

    @Override
    public Optional<HoldingsImport> findLatest() {
        return ImportSelection.defaultOf(findAllImports().stream().map(HoldingsImportRecord::toImportRecord).toList())
                .flatMap(r -> findByImportId(r.id()));
    }

    @Override
    public Optional<HoldingsImport> findByImportId(String importId) {
        if (importId == null) return Optional.empty();
        return findAllImports().stream()
                .filter(r -> r.id().equals(importId))
                .findFirst()
                .map(this::load);
    }

    private static String prefix(String platform) {
        return platform.toLowerCase(Locale.ROOT) + INFIX;
    }

    private Path file(String platform, String id) {
        return dataDir.resolve(prefix(platform) + id + ".csv");
    }

    private static Optional<HoldingsImportRecord> parseFileName(String fileName) {
        Matcher m = FILE_NAME.matcher(fileName);
        if (!m.find()) return Optional.empty();
        return ImportFileNames.parse(fileName, m.group()).map(parsed -> new HoldingsImportRecord(
                parsed.id(), parsed.date(), parsed.stamp(), m.group(1).toUpperCase(Locale.ROOT)));
    }

    private void write(Path path, List<Holding> holdings) throws IOException {
        try (var writer = new CSVWriter(Files.newBufferedWriter(path))) {
            writer.writeNext(HEADER);
            for (Holding h : holdings) {
                writer.writeNext(new String[]{
                        h.symbol(), h.description(), h.assetClass(), h.currency(),
                        h.quantity().toPlainString(), h.costBasis().toPlainString(),
                        h.markPrice().toPlainString(), h.positionValue().toPlainString(),
                        h.unrealisedPnl().toPlainString(), h.reportDate().toString()
                });
            }
        }
    }

    private HoldingsImport load(HoldingsImportRecord record) {
        Path path = file(record.platform(), record.id());
        try (var reader = new CSVReader(Files.newBufferedReader(path))) {
            List<Holding> holdings = reader.readAll().stream()
                    .skip(1)
                    .filter(r -> r.length > 0 && !"symbol".equals(r[0]))
                    .map(r -> parse(r, record))
                    .toList();
            return new HoldingsImport(record.platform(), record.date(), holdings);
        } catch (IOException | CsvException e) {
            throw new RepositoryException("Failed to read holdings file: " + path, e);
        }
    }

    private static Holding parse(String[] p, HoldingsImportRecord record) {
        LocalDate reportDate = p.length >= 10 && !p[9].isBlank()
                ? LocalDate.parse(p[9]) : record.date();
        return new Holding(record.platform(), p[0], p[1], p[2], p[3],
                new BigDecimal(p[4]), new BigDecimal(p[5]), new BigDecimal(p[6]),
                new BigDecimal(p[7]), new BigDecimal(p[8]), reportDate);
    }
}
