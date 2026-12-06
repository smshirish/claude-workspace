package com.finance.app.application.service;

import com.finance.app.domain.model.AccountType;
import com.finance.app.domain.model.BankAccount;
import com.finance.app.domain.model.FxRates;
import com.finance.app.domain.model.IbkrPosition;
import com.finance.app.domain.model.IbkrSnapshot;
import com.finance.app.domain.model.IbkrTrade;
import com.finance.app.domain.model.PortfolioView;
import com.finance.app.domain.port.out.FxRateConfigRepository;
import com.finance.app.domain.port.out.IbkrSnapshotRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.BDDMockito.*;

@ExtendWith(MockitoExtension.class)
class PortfolioApplicationServiceTest {

    @Mock private PortfolioAccountRepository accountRepo;
    @Mock private IbkrSnapshotRepository ibkrRepo;
    @Mock private FxRateConfigRepository fxRepo;
    @Mock private com.finance.app.domain.port.out.TradeRepository tradeRepo;

    private PortfolioApplicationService sut;

    @BeforeEach
    void setUp() {
        sut = create(accountRepo, ibkrRepo, fxRepo, tradeRepo);
    }

    // Target ctor is (accounts, ibkr, fx). Until the legacy parser param is removed from main (#20),
    // pass null for any extra trailing params so this compiles before and after the dev stage.
    private static PortfolioApplicationService create(Object... deps) {
        try {
            var ctor = PortfolioApplicationService.class.getConstructors()[0];
            Object[] args = new Object[ctor.getParameterCount()];
            System.arraycopy(deps, 0, args, 0, Math.min(deps.length, args.length));
            return (PortfolioApplicationService) ctor.newInstance(args);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    // T.SVC1
    @Test
    void getPortfolio_noAccountsNoIbkrSnapshot_returnsPortfolioViewWithAllEmptySections() {
        given(accountRepo.findLatestPerAccount()).willReturn(List.of());
        given(ibkrRepo.findLatest()).willReturn(Optional.empty());
        given(fxRepo.load()).willReturn(FxRates.empty());

        PortfolioView view = sut.getPortfolio();

        assertThat(view.accountRows()).isEmpty();
        assertThat(view.ibkrHoldingRows()).isEmpty();
        assertThat(view.realisedPnlRows()).isEmpty();
        assertThat(view.grandTotalChf()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    // T.SVC2
    @Test
    void getPortfolio_accountWithFxRate_computesChfBalanceCorrectly() {
        var account = BankAccount.create("ING", "ACC-001", AccountType.CHECKING,
                new BigDecimal("100.00"), "USD", LocalDate.of(2024, 12, 1));
        given(accountRepo.findLatestPerAccount()).willReturn(List.of(account));
        given(ibkrRepo.findLatest()).willReturn(Optional.empty());
        given(fxRepo.load()).willReturn(FxRates.of(Map.of("USD", new BigDecimal("0.90"))));

        PortfolioView view = sut.getPortfolio();

        assertThat(view.accountRows()).hasSize(1);
        assertThat(view.accountRows().get(0).balanceChf()).isEqualByComparingTo("90.00");
        assertThat(view.accountRows().get(0).fxFallback()).isFalse();
    }

    // T.SVC3
    @Test
    void getPortfolio_ibkrPositionWithMissingFxRate_usesFallbackRateAndMarksFxFallback() {
        var position = new IbkrPosition(
                "AAPL", "Apple Inc", "STK", "JPY",
                new BigDecimal("10"), new BigDecimal("1500.00"), new BigDecimal("170.00"),
                new BigDecimal("1700.00"), new BigDecimal("200.00"), LocalDate.of(2024, 12, 1)
        );
        var snapshot = new IbkrSnapshot(LocalDate.of(2024, 12, 1), List.of(position), List.of());
        given(accountRepo.findLatestPerAccount()).willReturn(List.of());
        given(ibkrRepo.findLatest()).willReturn(Optional.of(snapshot));
        given(fxRepo.load()).willReturn(FxRates.of(Map.of("USD", new BigDecimal("0.90"))));

        PortfolioView view = sut.getPortfolio();

        assertThat(view.ibkrHoldingRows()).hasSize(1);
        assertThat(view.ibkrHoldingRows().get(0).fxFallback()).isTrue();
        assertThat(view.ibkrHoldingRows().get(0).unrealisedPnlChf()).isEqualByComparingTo("200.00");
    }

    // T.SVC4
    @Test
    void getPortfolio_ibkrPositionsPresent_computesIbkrHoldingsSubtotalCorrectly() {
        var position1 = new IbkrPosition(
                "AAPL", "Apple Inc", "STK", "USD",
                new BigDecimal("10"), new BigDecimal("1500.00"), new BigDecimal("100.00"),
                new BigDecimal("1000.00"), new BigDecimal("100.00"), LocalDate.of(2024, 12, 1)
        );
        var position2 = new IbkrPosition(
                "MSFT", "Microsoft", "STK", "USD",
                new BigDecimal("5"), new BigDecimal("3000.00"), new BigDecimal("400.00"),
                new BigDecimal("2000.00"), new BigDecimal("50.00"), LocalDate.of(2024, 12, 1)
        );
        var snapshot = new IbkrSnapshot(LocalDate.of(2024, 12, 1), List.of(position1, position2), List.of());
        given(accountRepo.findLatestPerAccount()).willReturn(List.of());
        given(ibkrRepo.findLatest()).willReturn(Optional.of(snapshot));
        given(fxRepo.load()).willReturn(FxRates.of(Map.of("USD", new BigDecimal("0.90"))));

        PortfolioView view = sut.getPortfolio();

        assertThat(view.ibkrHoldingRows()).hasSize(2);
        // subtotal = (1000.00 + 2000.00) * 0.90 = 2700.00
        assertThat(view.ibkrHoldingsSubtotalChf()).isEqualByComparingTo("2700.00");
    }

    // T.SVC5
    @Test
    void getPortfolio_ibkrTradesPresent_computesRealisedPnlSubtotalCorrectly() {
        var trade1 = new IbkrTrade(
                "AAPL", LocalDateTime.of(2024, 11, 10, 9, 30, 0),
                new BigDecimal("5"), new BigDecimal("150.00"), new BigDecimal("750.00"),
                new BigDecimal("-3.00"), new BigDecimal("100.00"), "USD"
        );
        var trade2 = new IbkrTrade(
                "MSFT", LocalDateTime.of(2024, 11, 15, 10, 30, 0),
                new BigDecimal("3"), new BigDecimal("400.00"), new BigDecimal("1200.00"),
                new BigDecimal("-5.00"), new BigDecimal("200.00"), "USD"
        );
        var snapshot = new IbkrSnapshot(LocalDate.of(2024, 12, 1), List.of(), List.of());
        given(accountRepo.findLatestPerAccount()).willReturn(List.of());
        given(ibkrRepo.findLatest()).willReturn(Optional.of(snapshot));
        given(tradeRepo.findAll()).willReturn(List.of(trade1, trade2));
        given(fxRepo.load()).willReturn(FxRates.of(Map.of("USD", new BigDecimal("0.90"))));

        PortfolioView view = sut.getPortfolio();

        assertThat(view.realisedPnlRows()).hasSize(2);
        // subtotal = (100.00 + 200.00) * 0.90 = 270.00
        assertThat(view.realisedPnlSubtotalChf()).isEqualByComparingTo("270.00");
        assertThat(view.grandTotalChf()).isEqualByComparingTo("270.00");
    }

    // T.SVC6 (#21): P&L rows come from the trade repository; CHF conversion and fallback flag kept
    @Test
    void getPortfolio_tradesFromRepository_convertToChfAndFlagFallback() {
        var usd = new IbkrTrade("AAPL", LocalDateTime.of(2024, 11, 10, 9, 30),
                new BigDecimal("5"), new BigDecimal("150.00"), new BigDecimal("750.00"),
                new BigDecimal("-3.00"), new BigDecimal("100.00"), "USD");
        var jpy = new IbkrTrade("SONY", LocalDateTime.of(2024, 11, 11, 9, 30),
                new BigDecimal("1"), new BigDecimal("10"), new BigDecimal("10"),
                new BigDecimal("-1"), new BigDecimal("50.00"), "JPY");
        given(accountRepo.findLatestPerAccount()).willReturn(List.of());
        given(ibkrRepo.findLatest()).willReturn(Optional.empty());
        given(tradeRepo.findAll()).willReturn(List.of(usd, jpy));
        given(fxRepo.load()).willReturn(FxRates.of(Map.of("USD", new BigDecimal("0.90"))));

        PortfolioView view = sut.getPortfolio();

        assertThat(view.realisedPnlRows()).hasSize(2);
        assertThat(view.realisedPnlRows().get(0).realisedPnlChf()).isEqualByComparingTo("90.00");
        assertThat(view.realisedPnlRows().get(0).fxFallback()).isFalse();
        assertThat(view.realisedPnlRows().get(1).fxFallback()).isTrue();
    }

    // T.SVC7 (#21): trades inside the latest snapshot are ignored
    @Test
    void getPortfolio_snapshotTradesIgnored() {
        var snapTrade = new IbkrTrade("AAPL", LocalDateTime.of(2024, 11, 10, 9, 30),
                new BigDecimal("5"), new BigDecimal("150.00"), new BigDecimal("750.00"),
                new BigDecimal("-3.00"), new BigDecimal("100.00"), "USD");
        var snapshot = new IbkrSnapshot(LocalDate.of(2024, 12, 1), List.of(), List.of(snapTrade));
        given(accountRepo.findLatestPerAccount()).willReturn(List.of());
        given(ibkrRepo.findLatest()).willReturn(Optional.of(snapshot));
        given(tradeRepo.findAll()).willReturn(List.of());
        given(fxRepo.load()).willReturn(FxRates.of(Map.of("USD", new BigDecimal("0.90"))));

        PortfolioView view = sut.getPortfolio();

        assertThat(view.realisedPnlRows()).isEmpty();
        assertThat(view.realisedPnlSubtotalChf()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    // T.SVC8 (#21): empty trade repository with a snapshot present leaves holdings unchanged
    @Test
    void getPortfolio_noTradesWithSnapshot_holdingsUnchanged() {
        var position = new IbkrPosition(
                "AAPL", "Apple Inc", "STK", "USD",
                new BigDecimal("10"), new BigDecimal("1500.00"), new BigDecimal("100.00"),
                new BigDecimal("1000.00"), new BigDecimal("100.00"), LocalDate.of(2024, 12, 1));
        var snapshot = new IbkrSnapshot(LocalDate.of(2024, 12, 1), List.of(position), List.of());
        given(accountRepo.findLatestPerAccount()).willReturn(List.of());
        given(ibkrRepo.findLatest()).willReturn(Optional.of(snapshot));
        given(tradeRepo.findAll()).willReturn(List.of());
        given(fxRepo.load()).willReturn(FxRates.of(Map.of("USD", new BigDecimal("0.90"))));

        PortfolioView view = sut.getPortfolio();

        assertThat(view.ibkrHoldingRows()).hasSize(1);
        assertThat(view.ibkrHoldingsSubtotalChf()).isEqualByComparingTo("900.00");
        assertThat(view.realisedPnlRows()).isEmpty();
        assertThat(view.realisedPnlSubtotalChf()).isEqualByComparingTo(BigDecimal.ZERO);
    }

}
