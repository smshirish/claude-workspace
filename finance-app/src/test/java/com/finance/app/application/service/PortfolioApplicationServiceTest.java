package com.finance.app.application.service;

import com.finance.app.domain.model.AccountType;
import com.finance.app.domain.model.BankAccount;
import com.finance.app.domain.model.FxRates;
import com.finance.app.domain.model.IbkrPosition;
import com.finance.app.domain.model.IbkrSnapshot;
import com.finance.app.domain.model.PortfolioView;
import com.finance.app.domain.port.out.FxRateConfigRepository;
import com.finance.app.domain.port.out.IbkrFlexQueryParser;
import com.finance.app.domain.port.out.IbkrSnapshotRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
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
    @Mock private IbkrFlexQueryParser parser;

    private PortfolioApplicationService sut;

    @BeforeEach
    void setUp() {
        sut = new PortfolioApplicationService(accountRepo, ibkrRepo, fxRepo, parser);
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
}
