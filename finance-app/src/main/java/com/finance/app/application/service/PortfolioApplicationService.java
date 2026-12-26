package com.finance.app.application.service;

import com.finance.app.domain.model.BankAccount;
import com.finance.app.domain.model.FxRates;
import com.finance.app.domain.model.Holding;
import com.finance.app.domain.model.HoldingsImport;
import com.finance.app.domain.model.HoldingsImportRecord;
import com.finance.app.domain.model.IbkrTrade;
import com.finance.app.domain.model.PortfolioView;
import com.finance.app.domain.port.in.GetPortfolioUseCase;
import com.finance.app.domain.port.out.FxRateConfigRepository;
import com.finance.app.domain.port.out.HoldingsRepository;
import com.finance.app.domain.port.out.IbkrFxRateRepository;
import com.finance.app.domain.port.out.SnapshotAwareAccountRepository;
import com.finance.app.domain.port.out.TradeRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class PortfolioApplicationService implements GetPortfolioUseCase {

    private final SnapshotAwareAccountRepository accountRepository;
    private final HoldingsRepository holdingsRepository;
    private final FxRateConfigRepository fxRateConfigRepository;
    private final TradeRepository tradeRepository;
    private final IbkrFxRateRepository ibkrFxRateRepository;

    public PortfolioApplicationService(
            SnapshotAwareAccountRepository accountRepository,
            HoldingsRepository holdingsRepository,
            FxRateConfigRepository fxRateConfigRepository,
            TradeRepository tradeRepository,
            IbkrFxRateRepository ibkrFxRateRepository) {
        this.tradeRepository = tradeRepository;
        this.accountRepository = accountRepository;
        this.holdingsRepository = holdingsRepository;
        this.fxRateConfigRepository = fxRateConfigRepository;
        this.ibkrFxRateRepository = ibkrFxRateRepository;
    }

    @Override
    public PortfolioView getPortfolio() {
        return getPortfolio(null);
    }

    private PortfolioView build(Optional<HoldingsImport> holdingsImport) {
        List<BankAccount> accounts = accountRepository.findLatestPerAccount();
        FxRates fxRates = fxRateConfigRepository.load().withIbkrRates(ibkrFxRateRepository.findAll());

        List<PortfolioView.AccountRow> accountRows = new ArrayList<>();
        BigDecimal accountsSubtotal = BigDecimal.ZERO;
        for (BankAccount account : accounts) {
            FxRates.RateResult rate = fxRates.rate(account.currency());
            BigDecimal balanceChf = account.balance().multiply(rate.value()).setScale(2, RoundingMode.HALF_UP);
            accountRows.add(new PortfolioView.AccountRow(
                    account.bankName(), account.accountNumber(),
                    account.accountType().name(), account.asOfDate(),
                    account.balance(), account.currency(), balanceChf, rate.isFallback()
            ));
            accountsSubtotal = accountsSubtotal.add(balanceChf);
        }

        List<PortfolioView.HoldingRow> holdingRows = new ArrayList<>();
        List<PortfolioView.RealisedPnlRow> pnlRows = new ArrayList<>();
        BigDecimal holdingsSubtotal = BigDecimal.ZERO;
        BigDecimal realisedPnlSubtotal = BigDecimal.ZERO;

        if (holdingsImport.isPresent()) {
            for (Holding holding : holdingsImport.get().holdings()) {
                FxRates.RateResult rate = fxRates.rate(holding.currency());
                BigDecimal unrealisedPnlChf = holding.unrealisedPnl().multiply(rate.value()).setScale(2, RoundingMode.HALF_UP);
                var holdingRow = new PortfolioView.HoldingRow(
                        holding.platform(), holding.symbol(), holding.description(), holding.assetClass(),
                        holding.currency(), holding.quantity(), holding.costBasis(),
                        holding.markPrice(), holding.positionValue(), holding.unrealisedPnl(),
                        unrealisedPnlChf, holding.reportDate(), rate.value(), rate.isFallback(), rate.date()
                );
                holdingRows.add(holdingRow);
                holdingsSubtotal = holdingsSubtotal.add(holdingRow.positionValueChf());
            }
        }

        for (IbkrTrade trade : tradeRepository.findAll()) {
            FxRates.RateResult rate = fxRates.rate(trade.currency());
            BigDecimal realisedPnlChf = trade.realisedPnl().multiply(rate.value()).setScale(2, RoundingMode.HALF_UP);
            pnlRows.add(new PortfolioView.RealisedPnlRow(
                    trade.symbol(), trade.dateTime(), trade.quantity(), trade.tradePrice(),
                    trade.proceeds(), trade.commission(), trade.realisedPnl(),
                    realisedPnlChf, trade.currency(), rate.value(), rate.isFallback(), rate.date()
            ));
            realisedPnlSubtotal = realisedPnlSubtotal.add(realisedPnlChf);
        }

        BigDecimal grandTotal = accountsSubtotal.add(holdingsSubtotal).add(realisedPnlSubtotal);
        return new PortfolioView(accountRows, holdingRows, pnlRows,
                accountsSubtotal, holdingsSubtotal, realisedPnlSubtotal, grandTotal);
    }

    @Override
    public PortfolioView getPortfolio(String importId) {
        return build(importId == null
                ? holdingsRepository.findLatest()
                : holdingsRepository.findByImportId(importId)
                        .or(holdingsRepository::findLatest));
    }

    @Override
    public List<HoldingsImportRecord> getPortfolioImports() {
        return holdingsRepository.findAllImports();
    }
}
