package com.finance.app.infrastructure.adapter.out.persistence;

import com.finance.app.domain.model.IbkrTrade;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;

import static com.finance.app.testsupport.TradeTestSupport.trade;
import static com.finance.app.testsupport.TradeTestSupport.tradeId;
import static org.assertj.core.api.Assertions.assertThat;

class CsvFileTradeRepositoryTest {

    @TempDir Path dir;

    private static final LocalDateTime T = LocalDateTime.of(2026, 8, 9, 19, 59);

    // T.CTR1
    @Test
    void findAll_missingFile_returnsEmptyList() {
        assertThat(new CsvFileTradeRepository(dir.resolve("trades.csv")).findAll()).isEmpty();
    }

    // T.CTR2
    @Test
    void roundTrip_keepsPrecisionAndNullAndNonNullTradeId() {
        var repo = new CsvFileTradeRepository(dir.resolve("nested/trades.csv"));
        var a = trade("AAPL", T, "-10.50", "150.123456789", "-16.329664", "-1.2", "0.000001", "USD", "T1");
        var b = trade("MSFT", T.plusDays(1), "5", "400", "2000", "-1", "25.5", "USD", null);

        repo.replaceAll(List.of(a, b));
        List<IbkrTrade> read = repo.findAll();

        assertThat(read).hasSize(2);
        assertThat(read.get(0).symbol()).isEqualTo("AAPL");
        assertThat(read.get(0).dateTime()).isEqualTo(T);
        assertThat(read.get(0).quantity().toPlainString()).isEqualTo("-10.50");
        assertThat(read.get(0).tradePrice().toPlainString()).isEqualTo("150.123456789");
        assertThat(read.get(0).proceeds().toPlainString()).isEqualTo("-16.329664");
        assertThat(read.get(0).realisedPnl().toPlainString()).isEqualTo("0.000001");
        assertThat(tradeId(read.get(0))).isEqualTo("T1");
        assertThat(read.get(1).symbol()).isEqualTo("MSFT");
        assertThat(tradeId(read.get(1))).isNull();
    }

    // T.CTR3
    @Test
    void findAll_oldEightColumnFile_readsWithNullTradeId() throws IOException {
        Path f = dir.resolve("trades.csv");
        Files.writeString(f, "symbol,dateTime,quantity,tradePrice,proceeds,commission,realisedPnl,currency\n"
                + "AAPL,2026-08-09T19:59,5,150,750,-1,10,USD\n");

        List<IbkrTrade> read = new CsvFileTradeRepository(f).findAll();

        assertThat(read).hasSize(1);
        assertThat(read.get(0).symbol()).isEqualTo("AAPL");
        assertThat(tradeId(read.get(0))).isNull();
    }

    // T.CTR6 (feature 34, R1, R9)
    @Test
    void roundTrip_keepsImportedAt_andNullStaysNull() {
        var repo = new CsvFileTradeRepository(dir.resolve("trades.csv"));
        LocalDateTime at = LocalDateTime.of(2026, 12, 25, 14, 30, 12, 345_000_000);
        var stamped = trade("AAPL", T, "1", "1", "T1").withImportedAt(at);
        var unstamped = trade("MSFT", T, "1", "1", "T2");

        repo.replaceAll(List.of(stamped, unstamped));
        List<IbkrTrade> read = repo.findAll();

        assertThat(read.get(0).importedAt()).isEqualTo(at);
        assertThat(read.get(1).importedAt()).isNull();
    }

    // T.CTR7 (feature 34, R9): legacy 8- and 9-column rows read with null importedAt
    @Test
    void findAll_legacyRows_importedAtNull() throws IOException {
        Path f = dir.resolve("trades.csv");
        Files.writeString(f, "symbol,dateTime,quantity,tradePrice,proceeds,commission,realisedPnl,currency,tradeId\n"
                + "AAPL,2026-08-09T19:59,5,150,750,-1,10,USD,T1\n"
                + "MSFT,2026-08-09T19:59,5,150,750,-1,10,USD,T2,\n");

        List<IbkrTrade> read = new CsvFileTradeRepository(f).findAll();

        assertThat(read).hasSize(2);
        assertThat(read).allSatisfy(t -> assertThat(t.importedAt()).isNull());
    }

    // T.CTR4
    @Test
    void replaceAll_secondCallReplacesAndDoesNotAppend() {
        var repo = new CsvFileTradeRepository(dir.resolve("trades.csv"));
        repo.replaceAll(List.of(trade("A", T, "1", "1", "T1"), trade("B", T, "1", "1", "T2"), trade("C", T, "1", "1", "T3")));

        repo.replaceAll(List.of(trade("D", T, "1", "1", "T4")));

        assertThat(repo.findAll()).extracting(IbkrTrade::symbol).containsExactly("D");
    }

    // T.CTR8 (#35): per-import trades file next to trades.csv, header plus rows
    @Test
    void saveImportTrades_writesPerImportFileWithHeaderAndRows() throws IOException {
        var repo = new CsvFileTradeRepository(dir.resolve("trades.csv"));

        repo.saveImportTrades("2026-12-04_20261225T143012345",
                List.of(trade("AAPL", T, "5", "150", "T1"), trade("MSFT", T, "3", "400", "T2")));

        List<String> lines = Files.readAllLines(dir.resolve("ibkr-trades-2026-12-04_20261225T143012345.csv"));
        assertThat(lines).hasSize(3);
        assertThat(lines.get(0)).startsWith("\"symbol\",\"dateTime\",\"quantity\"");
        assertThat(lines.get(1)).startsWith("\"AAPL\",");
        assertThat(lines.get(2)).startsWith("\"MSFT\",");
    }

    // T.CTR9 (#35): an empty list still writes the header-only file
    @Test
    void saveImportTrades_emptyList_writesHeaderOnlyFile() throws IOException {
        var repo = new CsvFileTradeRepository(dir.resolve("trades.csv"));

        repo.saveImportTrades("2026-12-04", List.of());

        List<String> lines = Files.readAllLines(dir.resolve("ibkr-trades-2026-12-04.csv"));
        assertThat(lines).hasSize(1);
        assertThat(lines.get(0)).startsWith("\"symbol\",\"dateTime\",\"quantity\"");
    }

    // T.CTR5
    @Test
    void replaceAll_leavesNoTmpFileBehind() throws IOException {
        var repo = new CsvFileTradeRepository(dir.resolve("trades.csv"));

        repo.replaceAll(List.of(trade("A", T, "1", "1", "T1")));

        try (Stream<Path> s = Files.list(dir)) {
            assertThat(s.map(p -> p.getFileName().toString())).containsExactly("trades.csv");
        }
    }
}
