package com.finance.app.application.service;

import com.finance.app.domain.model.BankAccount;
import com.finance.app.domain.model.FxRates;
import com.finance.app.domain.model.IbkrPosition;
import com.finance.app.domain.model.IbkrSnapshot;
import com.finance.app.domain.model.IbkrTrade;
import com.finance.app.domain.model.PortfolioView;
import com.finance.app.domain.port.in.GetPortfolioUseCase;
import com.finance.app.domain.port.in.ImportIbkrSnapshotUseCase;
import com.finance.app.domain.port.in.ImportResult;
import com.finance.app.domain.port.out.FxRateConfigRepository;
import com.finance.app.domain.port.out.IbkrFlexQueryParser;
import com.finance.app.domain.port.out.IbkrSnapshotRepository;
import com.finance.app.domain.port.out.SnapshotAwareAccountRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class PortfolioApplicationService implements GetPortfolioUseCase, ImportIbkrSnapshotUseCase {

    private final SnapshotAwareAccountRepository accountRepository;
    private final IbkrSnapshotRepository ibkrSnapshotRepository;
    private final FxRateConfigRepository fxRateConfigRepository;
    private final IbkrFlexQueryParser ibkrFlexQueryParser;

    public PortfolioApplicationService(
            SnapshotAwareAccountRepository accountRepository,
            IbkrSnapshotRepository ibkrSnapshotRepository,
            FxRateConfigRepository fxRateConfigRepository,
            IbkrFlexQueryParser ibkrFlexQueryParser) {
        this.accountRepository = accountRepository;
        this.ibkrSnapshotRepository = ibkrSnapshotRepository;
        this.fxRateConfigRepository = fxRateConfigRepository;
        this.ibkrFlexQueryParser = ibkrFlexQueryParser;
    }

    @Override
    public PortfolioView getPortfolio() {
        List<BankAccount> accounts = accountRepository.findLatestPerAccount();
        Optional<IbkrSnapshot> ibkrSnapshot = ibkrSnapshotRepository.findLatest();
        FxRates fxRates = fxRateConfigRepository.load();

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

        List<PortfolioView.IbkrHoldingRow> holdingRows = new ArrayList<>();
        List<PortfolioView.RealisedPnlRow> pnlRows = new ArrayList<>();
        BigDecimal ibkrHoldingsSubtotal = BigDecimal.ZERO;
        BigDecimal realisedPnlSubtotal = BigDecimal.ZERO;

        if (ibkrSnapshot.isPresent()) {
            IbkrSnapshot snapshot = ibkrSnapshot.get();
            for (IbkrPosition position : snapshot.positions()) {
                FxRates.RateResult rate = fxRates.rate(position.currency());
                BigDecimal unrealisedPnlChf = position.unrealisedPnl().multiply(rate.value()).setScale(2, RoundingMode.HALF_UP);
                BigDecimal positionValueChf = position.positionValue().multiply(rate.value()).setScale(2, RoundingMode.HALF_UP);
                holdingRows.add(new PortfolioView.IbkrHoldingRow(
                        position.symbol(), position.description(), position.assetClass(),
                        position.currency(), position.quantity(), position.costBasis(),
                        position.markPrice(), position.positionValue(), position.unrealisedPnl(),
                        unrealisedPnlChf, position.reportDate(), rate.isFallback()
                ));
                ibkrHoldingsSubtotal = ibkrHoldingsSubtotal.add(positionValueChf);
            }
            for (IbkrTrade trade : snapshot.trades()) {
                FxRates.RateResult rate = fxRates.rate(trade.currency());
                BigDecimal realisedPnlChf = trade.realisedPnl().multiply(rate.value()).setScale(2, RoundingMode.HALF_UP);
                pnlRows.add(new PortfolioView.RealisedPnlRow(
                        trade.symbol(), trade.dateTime(), trade.quantity(), trade.tradePrice(),
                        trade.proceeds(), trade.commission(), trade.realisedPnl(),
                        realisedPnlChf, trade.currency(), rate.isFallback()
                ));
                realisedPnlSubtotal = realisedPnlSubtotal.add(realisedPnlChf);
            }
        }

        BigDecimal grandTotal = accountsSubtotal.add(ibkrHoldingsSubtotal).add(realisedPnlSubtotal);
        return new PortfolioView(accountRows, holdingRows, pnlRows,
                accountsSubtotal, ibkrHoldingsSubtotal, realisedPnlSubtotal, grandTotal);
    }

    @Override
    public ImportResult importSnapshot(ImportIbkrCommand command) {
        IbkrSnapshot snapshot = ibkrFlexQueryParser.parse(command.inputStream(), command.filename());
        ibkrSnapshotRepository.save(snapshot);
        return new ImportResult(snapshot.positions().size(), snapshot.reportDate());
    }
}
