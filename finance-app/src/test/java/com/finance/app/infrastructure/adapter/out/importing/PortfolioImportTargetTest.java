package com.finance.app.infrastructure.adapter.out.importing;

import com.finance.app.domain.model.IbkrFxRate;
import com.finance.app.domain.model.IbkrFxRateMerge;
import com.finance.app.domain.model.IbkrSnapshot;
import com.finance.app.domain.model.IbkrTrade;
import com.finance.app.domain.model.TradeMerge;
import com.finance.app.domain.port.out.IbkrFxRateRepository;
import com.finance.app.domain.port.out.IbkrSnapshotRepository;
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

    private final IbkrSnapshotRepository snapshots = mock(IbkrSnapshotRepository.class);
    private final TradeRepository tradeRepo = mock(TradeRepository.class);

    private final IbkrFxRateRepository fxRateRepo = mock(IbkrFxRateRepository.class);

    private PortfolioImportTarget sut() {
        return new PortfolioImportTarget(snapshots, tradeRepo, fxRateRepo);
    }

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
        order.verify(snapshots).save(snapshot);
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
        org.assertj.core.api.Assertions.assertThat(new PortfolioImportTarget(null, null, null)).isNotNull();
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
        order.verify(snapshots).save(snapshot);
        List<IbkrTrade> expected = TradeMerge.addMissing(List.of(stored), List.of(dup, fresh));
        order.verify(tradeRepo).replaceAll(expected);
    }

    // T.PIT2
    @Test
    void save_snapshotWithoutTrades_savesSnapshotAndNeverTouchesTradeRepository() {
        var snapshot = new IbkrSnapshot(LocalDate.of(2026, 11, 30), List.of(), List.of());

        sut().save(snapshot);

        verify(snapshots).save(snapshot);
        verifyNoInteractions(tradeRepo);
    }

    // T.PIT3
    @Test
    void dataType_isPortfolio() {
        org.assertj.core.api.Assertions.assertThat(sut().dataType())
                .isEqualTo(com.finance.app.domain.model.importing.ImportDataType.PORTFOLIO);
    }
}
