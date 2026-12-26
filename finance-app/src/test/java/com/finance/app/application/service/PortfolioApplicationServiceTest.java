package com.finance.app.application.service;

import com.finance.app.domain.model.AccountType;
import com.finance.app.domain.model.BankAccount;
import com.finance.app.domain.model.FxRates;
import com.finance.app.domain.model.IbkrFxRate;
import com.finance.app.domain.port.out.IbkrFxRateRepository;
import com.finance.app.domain.model.Holding;
import com.finance.app.domain.model.HoldingsImport;
import com.finance.app.domain.model.HoldingsImportRecord;
import com.finance.app.domain.model.IbkrTrade;
import com.finance.app.domain.model.PortfolioView;
import com.finance.app.domain.port.out.FxRateConfigRepository;
import com.finance.app.domain.port.out.HoldingsRepository;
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
    @Mock private HoldingsRepository ibkrRepo;
    @Mock private FxRateConfigRepository fxRepo;
    @Mock private com.finance.app.domain.port.out.TradeRepository tradeRepo;

    @Mock private IbkrFxRateRepository ibkrFxRateRepo;

    private PortfolioApplicationService sut;

    @BeforeEach
    void setUp() {
        sut = new PortfolioApplicationService(accountRepo, ibkrRepo, fxRepo, tradeRepo, ibkrFxRateRepo);
    }

    private static final LocalDate RATE_DATE = LocalDate.of(2026, 12, 3);

    private void givenOneRowPerTable(String currency) {
        LocalDate date = LocalDate.of(2026, 12, 4);
        var account = BankAccount.create("Bank", "1", AccountType.SAVINGS,
                new BigDecimal("100"), currency, date);
        var position = new Holding("IBKR","AAPL", "Apple", "STK", currency, BigDecimal.ONE, BigDecimal.ONE,
                BigDecimal.ONE, new BigDecimal("200"), new BigDecimal("20"), date);
        var trade = new IbkrTrade("MSFT", LocalDateTime.of(2026, 12, 4, 10, 0), BigDecimal.ONE,
                BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ZERO, new BigDecimal("10"), currency);
        given(accountRepo.findLatestPerAccount()).willReturn(List.of(account));
        given(ibkrRepo.findLatest())
                .willReturn(Optional.of(new HoldingsImport("IBKR", date, List.of(position))));
        given(tradeRepo.findAll()).willReturn(List.of(trade));
        given(fxRepo.load()).willReturn(FxRates.of(Map.of("USD", new BigDecimal("0.90"))));
    }

    // T.SVCFX1
    @Test
    void getPortfolio_ibkrRate_usedForAllTablesAndTotalsWithDate() {
        givenOneRowPerTable("USD");
        given(ibkrFxRateRepo.findAll())
                .willReturn(List.of(new IbkrFxRate("USD", "CHF", RATE_DATE, new BigDecimal("0.80"))));

        PortfolioView view = sut.getPortfolio();

        var holding = view.holdingRows().get(0);
        var pnl = view.realisedPnlRows().get(0);
        assertThat(view.accountRows().get(0).balanceChf()).isEqualByComparingTo("80.00");
        assertThat(holding.unrealisedPnlChf()).isEqualByComparingTo("16.00");
        assertThat(holding.fxRate()).isEqualByComparingTo("0.80");
        assertThat(holding.fxRateDate()).isEqualTo(RATE_DATE);
        assertThat(pnl.realisedPnlChf()).isEqualByComparingTo("8.00");
        assertThat(pnl.fxRate()).isEqualByComparingTo("0.80");
        assertThat(pnl.fxRateDate()).isEqualTo(RATE_DATE);
        assertThat(view.accountsSubtotalChf()).isEqualByComparingTo("80.00");
        assertThat(view.holdingsSubtotalChf()).isEqualByComparingTo("160.00");
        assertThat(view.realisedPnlSubtotalChf()).isEqualByComparingTo("8.00");
        assertThat(view.grandTotalChf()).isEqualByComparingTo("248.00");
    }

    // T.SVCFX2
    @Test
    void getPortfolio_onlyJsonRate_noDateNoFallback() {
        givenOneRowPerTable("USD");

        PortfolioView view = sut.getPortfolio();

        var holding = view.holdingRows().get(0);
        var pnl = view.realisedPnlRows().get(0);
        assertThat(view.accountRows().get(0).fxFallback()).isFalse();
        assertThat(holding.fxRate()).isEqualByComparingTo("0.90");
        assertThat(holding.fxRateDate()).isNull();
        assertThat(holding.fxFallback()).isFalse();
        assertThat(pnl.fxRate()).isEqualByComparingTo("0.90");
        assertThat(pnl.fxRateDate()).isNull();
        assertThat(pnl.fxFallback()).isFalse();
    }

    // T.SVCFX3
    @Test
    void getPortfolio_noRate_fallbackOneWithoutDate() {
        givenOneRowPerTable("JPY");

        PortfolioView view = sut.getPortfolio();

        var holding = view.holdingRows().get(0);
        var pnl = view.realisedPnlRows().get(0);
        assertThat(view.accountRows().get(0).fxFallback()).isTrue();
        assertThat(holding.fxRate()).isEqualByComparingTo("1");
        assertThat(holding.fxRateDate()).isNull();
        assertThat(holding.fxFallback()).isTrue();
        assertThat(pnl.fxRate()).isEqualByComparingTo("1");
        assertThat(pnl.fxRateDate()).isNull();
        assertThat(pnl.fxFallback()).isTrue();
    }

    // T.SVCFX4
    @Test
    void constructor_acceptsIbkrRateRepository() {
        assertThat(new PortfolioApplicationService(null, null, null, null, null)).isNotNull();
    }

    // T.SVC1
    @Test
    void getPortfolio_noAccountsNoIbkrSnapshot_returnsPortfolioViewWithAllEmptySections() {
        given(accountRepo.findLatestPerAccount()).willReturn(List.of());
        given(ibkrRepo.findLatest()).willReturn(Optional.empty());
        given(fxRepo.load()).willReturn(FxRates.empty());

        PortfolioView view = sut.getPortfolio();

        assertThat(view.accountRows()).isEmpty();
        assertThat(view.holdingRows()).isEmpty();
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
        var position = new Holding("IBKR",
                "AAPL", "Apple Inc", "STK", "JPY",
                new BigDecimal("10"), new BigDecimal("1500.00"), new BigDecimal("170.00"),
                new BigDecimal("1700.00"), new BigDecimal("200.00"), LocalDate.of(2024, 12, 1)
        );
        var snapshot = new HoldingsImport("IBKR", LocalDate.of(2024, 12, 1), List.of(position));
        given(accountRepo.findLatestPerAccount()).willReturn(List.of());
        given(ibkrRepo.findLatest()).willReturn(Optional.of(snapshot));
        given(fxRepo.load()).willReturn(FxRates.of(Map.of("USD", new BigDecimal("0.90"))));

        PortfolioView view = sut.getPortfolio();

        assertThat(view.holdingRows()).hasSize(1);
        assertThat(view.holdingRows().get(0).fxFallback()).isTrue();
        assertThat(view.holdingRows().get(0).unrealisedPnlChf()).isEqualByComparingTo("200.00");
    }

    // T.SVC4
    @Test
    void getPortfolio_ibkrPositionsPresent_computesIbkrHoldingsSubtotalCorrectly() {
        var position1 = new Holding("IBKR",
                "AAPL", "Apple Inc", "STK", "USD",
                new BigDecimal("10"), new BigDecimal("1500.00"), new BigDecimal("100.00"),
                new BigDecimal("1000.00"), new BigDecimal("100.00"), LocalDate.of(2024, 12, 1)
        );
        var position2 = new Holding("IBKR",
                "MSFT", "Microsoft", "STK", "USD",
                new BigDecimal("5"), new BigDecimal("3000.00"), new BigDecimal("400.00"),
                new BigDecimal("2000.00"), new BigDecimal("50.00"), LocalDate.of(2024, 12, 1)
        );
        var snapshot = new HoldingsImport("IBKR", LocalDate.of(2024, 12, 1), List.of(position1, position2));
        given(accountRepo.findLatestPerAccount()).willReturn(List.of());
        given(ibkrRepo.findLatest()).willReturn(Optional.of(snapshot));
        given(fxRepo.load()).willReturn(FxRates.of(Map.of("USD", new BigDecimal("0.90"))));

        PortfolioView view = sut.getPortfolio();

        assertThat(view.holdingRows()).hasSize(2);
        // subtotal = (1000.00 + 2000.00) * 0.90 = 2700.00
        assertThat(view.holdingsSubtotalChf()).isEqualByComparingTo("2700.00");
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
        var snapshot = new HoldingsImport("IBKR", LocalDate.of(2024, 12, 1), List.of());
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

    // T.SVC7 (#21): the holdings import carries no trades; P&L comes only from the trade repository
    @Test
    void getPortfolio_snapshotTradesIgnored() {
        var snapshot = new HoldingsImport("IBKR", LocalDate.of(2024, 12, 1), List.of());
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
        var position = new Holding("IBKR",
                "AAPL", "Apple Inc", "STK", "USD",
                new BigDecimal("10"), new BigDecimal("1500.00"), new BigDecimal("100.00"),
                new BigDecimal("1000.00"), new BigDecimal("100.00"), LocalDate.of(2024, 12, 1));
        var snapshot = new HoldingsImport("IBKR", LocalDate.of(2024, 12, 1), List.of(position));
        given(accountRepo.findLatestPerAccount()).willReturn(List.of());
        given(ibkrRepo.findLatest()).willReturn(Optional.of(snapshot));
        given(tradeRepo.findAll()).willReturn(List.of());
        given(fxRepo.load()).willReturn(FxRates.of(Map.of("USD", new BigDecimal("0.90"))));

        PortfolioView view = sut.getPortfolio();

        assertThat(view.holdingRows()).hasSize(1);
        assertThat(view.holdingsSubtotalChf()).isEqualByComparingTo("900.00");
        assertThat(view.realisedPnlRows()).isEmpty();
        assertThat(view.realisedPnlSubtotalChf()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    private static HoldingsImport snapshotOf(LocalDate date, String symbol) {
        return snapshotOf("IBKR", date, symbol);
    }

    private static HoldingsImport snapshotOf(String platform, LocalDate date, String symbol) {
        var position = new Holding(platform, symbol, symbol, "STK", "USD", BigDecimal.ONE, BigDecimal.ONE,
                BigDecimal.ONE, new BigDecimal("200"), new BigDecimal("20"), date);
        return new HoldingsImport(platform, date, List.of(position));
    }

    // T.SVC35-1 (#35, R6): holding rows carry the stored platform
    @Test
    void getPortfolio_holdingRowsCarryStoredPlatform() {
        var date = LocalDate.of(2026, 12, 4);
        given(ibkrRepo.findLatest()).willReturn(Optional.of(snapshotOf("UBS", date, "NESN")));
        given(accountRepo.findLatestPerAccount()).willReturn(List.of());
        given(tradeRepo.findAll()).willReturn(List.of());
        given(fxRepo.load()).willReturn(FxRates.of(Map.of("USD", new BigDecimal("0.90"))));

        PortfolioView view = sut.getPortfolio();

        assertThat(view.holdingRows()).extracting(PortfolioView.HoldingRow::platform).containsExactly("UBS");
        assertThat(view.holdingRows().get(0).unrealisedPnlChf()).isEqualByComparingTo("18.00");
    }

    // T.SVC34-1 (feature 34, R4, R11): chosen import supplies holdings; accounts/trades/FX stay current
    @Test
    void getPortfolio_withImportId_usesFindByImportId_otherDataUnchanged() {
        var date = LocalDate.of(2026, 12, 4);
        var account = BankAccount.create("Bank", "1", AccountType.SAVINGS, new BigDecimal("100"), "USD", date);
        var trade = new IbkrTrade("MSFT", LocalDateTime.of(2026, 12, 4, 10, 0), BigDecimal.ONE,
                BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ZERO, new BigDecimal("10"), "USD");
        given(ibkrRepo.findByImportId("earlier")).willReturn(Optional.of(snapshotOf(date.minusDays(30), "OLD")));
        given(accountRepo.findLatestPerAccount()).willReturn(List.of(account));
        given(tradeRepo.findAll()).willReturn(List.of(trade));
        given(fxRepo.load()).willReturn(FxRates.of(Map.of("USD", new BigDecimal("0.90"))));

        PortfolioView view = sut.getPortfolio("earlier");

        assertThat(view.holdingRows()).extracting(PortfolioView.HoldingRow::symbol).containsExactly("OLD");
        assertThat(view.holdingRows().get(0).unrealisedPnlChf()).isEqualByComparingTo("18.00");
        assertThat(view.accountRows()).hasSize(1);
        assertThat(view.realisedPnlRows()).hasSize(1);
        verify(ibkrRepo, never()).findLatest();
    }

    // T.SVC34-2 (R10): unknown id falls back to findLatest
    @Test
    void getPortfolio_unknownImportId_fallsBackToFindLatest() {
        var date = LocalDate.of(2026, 12, 4);
        given(ibkrRepo.findByImportId("bogus")).willReturn(Optional.empty());
        given(ibkrRepo.findLatest()).willReturn(Optional.of(snapshotOf(date, "NEW")));
        given(accountRepo.findLatestPerAccount()).willReturn(List.of());
        given(tradeRepo.findAll()).willReturn(List.of());
        given(fxRepo.load()).willReturn(FxRates.of(Map.of("USD", new BigDecimal("0.90"))));

        PortfolioView view = sut.getPortfolio("bogus");

        assertThat(view.holdingRows()).extracting(PortfolioView.HoldingRow::symbol).containsExactly("NEW");
    }

    // T.SVC34-3: null id → findLatest, no lookup by id
    @Test
    void getPortfolio_nullImportId_usesFindLatest() {
        var date = LocalDate.of(2026, 12, 4);
        given(ibkrRepo.findLatest()).willReturn(Optional.of(snapshotOf(date, "NEW")));
        given(accountRepo.findLatestPerAccount()).willReturn(List.of());
        given(tradeRepo.findAll()).willReturn(List.of());
        given(fxRepo.load()).willReturn(FxRates.of(Map.of("USD", new BigDecimal("0.90"))));

        PortfolioView view = sut.getPortfolio((String) null);

        assertThat(view.holdingRows()).hasSize(1);
        verify(ibkrRepo, never()).findByImportId(any());
    }

    // T.SVC34-4 (R4): imports listed from the repository
    @Test
    void getPortfolioImports_delegatesToRepository() {
        var r = new HoldingsImportRecord("id", LocalDate.of(2026, 12, 4), null, "UBS");
        given(ibkrRepo.findAllImports()).willReturn(List.of(r));

        assertThat(sut.getPortfolioImports()).containsExactly(r);
        assertThat(sut.getPortfolioImports().get(0).platform()).isEqualTo("UBS");
    }

}
