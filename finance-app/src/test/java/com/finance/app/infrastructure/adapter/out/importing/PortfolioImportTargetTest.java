package com.finance.app.infrastructure.adapter.out.importing;

import com.finance.app.domain.model.IbkrFxRate;
import com.finance.app.domain.model.IbkrFxRateMerge;
import com.finance.app.domain.model.IbkrSnapshot;
import com.finance.app.domain.model.IbkrTrade;
import com.finance.app.domain.model.TradeMerge;
import com.finance.app.domain.port.out.IbkrFxRateRepository;
import com.finance.app.domain.model.HoldingsImport;
import com.finance.app.domain.port.out.HoldingsRepository;
import com.finance.app.domain.port.out.TradeRepository;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static com.finance.app.testsupport.TradeTestSupport.trade;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

class PortfolioImportTargetTest {

    private static final String ID = "2026-11-30_20261225T143012345";
    private final HoldingsRepository snapshots = mock(HoldingsRepository.class);

    @org.junit.jupiter.api.BeforeEach
    void stubSavedId() {
        given(snapshots.save(any(HoldingsImport.class), any(LocalDateTime.class))).willReturn(ID);
    }

    private static HoldingsImport ibkr(LocalDate date, List<com.finance.app.domain.model.Holding> holdings) {
        return new HoldingsImport("IBKR", date, holdings);
    }
    private final TradeRepository tradeRepo = mock(TradeRepository.class);

    private final IbkrFxRateRepository fxRateRepo = mock(IbkrFxRateRepository.class);

    private PortfolioImportTarget sut() {
        return new PortfolioImportTarget(snapshots, tradeRepo, fxRateRepo, CLOCK);
    }

    private static final java.time.Clock CLOCK = java.time.Clock.fixed(
            java.time.Instant.parse("2026-12-25T14:30:12.345678900Z"), java.time.ZoneOffset.UTC);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 25, 14, 30, 12, 345_000_000);

    // T.PIT4
    @Test
    void save_withRates_savesSnapshotThenMergedRates() {
        var date = LocalDate.of(2026, 11, 30);
        var stored = new IbkrFxRate("EUR", "CHF", LocalDate.of(2026, 11, 20), new BigDecimal("0.91"));
        var incoming = new IbkrFxRate("USD", "CHF", date, new BigDecimal("0.85"));
        given(fxRateRepo.findAll()).willReturn(List.of(stored));
        var snapshot = new IbkrSnapshot(date, List.of(), List.of(), List.of(incoming));

        sut().save(snapshot);

        InOrder order = inOrder(snapshots, fxRateRepo);
        order.verify(snapshots).save(ibkr(date, List.of()), NOW);
        order.verify(fxRateRepo).replaceAll(IbkrFxRateMerge.merge(List.of(stored), List.of(incoming)));
    }

    // T.PIT5
    @Test
    void save_withoutRates_leavesRateStoreUntouched() {
        sut().save(new IbkrSnapshot(LocalDate.of(2026, 11, 30), List.of(), List.of(), List.of()));

        verifyNoInteractions(fxRateRepo);
    }

    // T.PIT6
    @Test
    void constructor_acceptsRateRepository() {
        org.assertj.core.api.Assertions.assertThat(new PortfolioImportTarget(null, null, null, null)).isNotNull();
    }

    // T.PIT1
    @Test
    void save_snapshotWithTrades_savesSnapshotThenReplacesWithMergedList() {
        LocalDateTime t = LocalDateTime.of(2026, 11, 20, 10, 30);
        var stored = trade("AAPL", t, "5", "150", "FLEX-1");
        var dup = trade("AAPL", t, "5", "150", null);
        var fresh = trade("MSFT", t, "3", "400", null);
        var snapshot = new IbkrSnapshot(LocalDate.of(2026, 11, 30), List.of(), List.of(dup, fresh));
        given(tradeRepo.findAll()).willReturn(List.of(stored));

        sut().save(snapshot);

        InOrder order = inOrder(snapshots, tradeRepo);
        order.verify(snapshots).save(ibkr(LocalDate.of(2026, 11, 30), List.of()), NOW);
        List<IbkrTrade> expected = TradeMerge.addMissing(List.of(stored),
                List.of(dup.withImportedAt(NOW), fresh.withImportedAt(NOW)));
        order.verify(tradeRepo).replaceAll(expected);
    }

    // T.PIT7 (feature 34, R1, R3): incoming new trades are stamped; stored trades keep their own importedAt
    @org.junit.jupiter.api.Test
    @SuppressWarnings("unchecked")
    void save_stampsIncomingTrades_storedKeepTheirImportedAt() {
        LocalDateTime t = LocalDateTime.of(2026, 11, 20, 10, 30);
        LocalDateTime earlier = LocalDateTime.of(2026, 11, 1, 8, 0);
        var stored = trade("AAPL", t, "5", "150", "FLEX-1").withImportedAt(earlier);
        var fresh = trade("MSFT", t, "3", "400", null);
        given(tradeRepo.findAll()).willReturn(List.of(stored));

        sut().save(new IbkrSnapshot(LocalDate.of(2026, 11, 30), List.of(), List.of(fresh)));

        var captor = org.mockito.ArgumentCaptor.forClass(List.class);
        verify(tradeRepo).replaceAll(captor.capture());
        List<IbkrTrade> saved = captor.getValue();
        org.assertj.core.api.Assertions.assertThat(saved).hasSize(2);
        org.assertj.core.api.Assertions.assertThat(saved.stream().filter(x -> x.symbol().equals("AAPL")).findFirst()
                .orElseThrow().importedAt()).isEqualTo(earlier);
        org.assertj.core.api.Assertions.assertThat(saved.stream().filter(x -> x.symbol().equals("MSFT")).findFirst()
                .orElseThrow().importedAt()).isEqualTo(NOW);
    }

    // T.PIT2
    @Test
    void save_snapshotWithoutTrades_savesSnapshotAndNeverMergesTrades() {
        var snapshot = new IbkrSnapshot(LocalDate.of(2026, 11, 30), List.of(), List.of());

        sut().save(snapshot);

        verify(snapshots).save(ibkr(LocalDate.of(2026, 11, 30), List.of()), NOW);
        verify(tradeRepo, never()).replaceAll(anyList());
        verify(tradeRepo, never()).findAll();
    }

    // T.PIT8 (#35, R4): holdings are saved as platform IBKR; the returned id goes to saveImportTrades
    @Test
    void save_savesIbkrHoldingsImport_andPassesReturnedIdToSaveImportTrades() {
        var date = LocalDate.of(2026, 11, 30);
        var holding = new com.finance.app.domain.model.Holding("IBKR", "AAPL", "Apple", "STK", "USD",
                BigDecimal.TEN, BigDecimal.TEN, BigDecimal.TEN, BigDecimal.TEN, BigDecimal.ONE, date);
        var trade = trade("AAPL", LocalDateTime.of(2026, 11, 20, 10, 30), "5", "150", "T1");
        var snapshot = new IbkrSnapshot(date, List.of(holding), List.of(trade));

        sut().save(snapshot);

        InOrder order = inOrder(snapshots, tradeRepo);
        order.verify(snapshots).save(new HoldingsImport("IBKR", date, List.of(holding)), NOW);
        order.verify(tradeRepo).saveImportTrades(ID, List.of(trade));
    }

    // T.PIT3
    @Test
    void dataType_isPortfolio() {
        org.assertj.core.api.Assertions.assertThat(sut().dataType())
                .isEqualTo(com.finance.app.domain.model.importing.ImportDataType.PORTFOLIO);
    }
}
