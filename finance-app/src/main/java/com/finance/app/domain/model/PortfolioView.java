package com.finance.app.domain.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class PortfolioView {

    public record AccountRow(
            String bankName, String accountNumber, String accountType,
            LocalDate asOfDate, BigDecimal balance, String currency,
            BigDecimal balanceChf, boolean fxFallback
    ) {}

    public record IbkrHoldingRow(
            String symbol, String description, String assetClass, String currency,
            BigDecimal quantity, BigDecimal costBasis, BigDecimal markPrice,
            BigDecimal positionValue, BigDecimal unrealisedPnl, BigDecimal unrealisedPnlChf,
            LocalDate reportDate, BigDecimal fxRate, boolean fxFallback, LocalDate fxRateDate
    ) {
        public IbkrHoldingRow(
                String symbol, String description, String assetClass, String currency,
                BigDecimal quantity, BigDecimal costBasis, BigDecimal markPrice,
                BigDecimal positionValue, BigDecimal unrealisedPnl, BigDecimal unrealisedPnlChf,
                LocalDate reportDate, BigDecimal fxRate, boolean fxFallback
        ) {
            this(symbol, description, assetClass, currency, quantity, costBasis, markPrice,
                    positionValue, unrealisedPnl, unrealisedPnlChf, reportDate, fxRate, fxFallback, null);
        }
    }

    public record RealisedPnlRow(
            String symbol, LocalDateTime dateTime, BigDecimal quantity, BigDecimal tradePrice,
            BigDecimal proceeds, BigDecimal commission, BigDecimal realisedPnl,
            BigDecimal realisedPnlChf, String currency, BigDecimal fxRate, boolean fxFallback, LocalDate fxRateDate
    ) {
        public RealisedPnlRow(
                String symbol, LocalDateTime dateTime, BigDecimal quantity, BigDecimal tradePrice,
                BigDecimal proceeds, BigDecimal commission, BigDecimal realisedPnl,
                BigDecimal realisedPnlChf, String currency, BigDecimal fxRate, boolean fxFallback
        ) {
            this(symbol, dateTime, quantity, tradePrice, proceeds, commission, realisedPnl,
                    realisedPnlChf, currency, fxRate, fxFallback, null);
        }
    }

    private final List<AccountRow> accountRows;
    private final List<IbkrHoldingRow> ibkrHoldingRows;
    private final List<RealisedPnlRow> realisedPnlRows;
    private final BigDecimal accountsSubtotalChf;
    private final BigDecimal ibkrHoldingsSubtotalChf;
    private final BigDecimal realisedPnlSubtotalChf;
    private final BigDecimal grandTotalChf;

    public PortfolioView(
            List<AccountRow> accountRows,
            List<IbkrHoldingRow> ibkrHoldingRows,
            List<RealisedPnlRow> realisedPnlRows,
            BigDecimal accountsSubtotalChf,
            BigDecimal ibkrHoldingsSubtotalChf,
            BigDecimal realisedPnlSubtotalChf,
            BigDecimal grandTotalChf
    ) {
        this.accountRows = List.copyOf(accountRows);
        this.ibkrHoldingRows = List.copyOf(ibkrHoldingRows);
        this.realisedPnlRows = List.copyOf(realisedPnlRows);
        this.accountsSubtotalChf = accountsSubtotalChf;
        this.ibkrHoldingsSubtotalChf = ibkrHoldingsSubtotalChf;
        this.realisedPnlSubtotalChf = realisedPnlSubtotalChf;
        this.grandTotalChf = grandTotalChf;
    }

    public static PortfolioView empty() {
        return new PortfolioView(
                List.of(), List.of(), List.of(),
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO
        );
    }

    public List<AccountRow> accountRows() { return accountRows; }
    public List<IbkrHoldingRow> ibkrHoldingRows() { return ibkrHoldingRows; }
    public List<RealisedPnlRow> realisedPnlRows() { return realisedPnlRows; }
    public BigDecimal accountsSubtotalChf() { return accountsSubtotalChf; }
    public BigDecimal ibkrHoldingsSubtotalChf() { return ibkrHoldingsSubtotalChf; }
    public BigDecimal realisedPnlSubtotalChf() { return realisedPnlSubtotalChf; }
    public BigDecimal grandTotalChf() { return grandTotalChf; }

    public LocalDate fxRateDate() {
        throw new UnsupportedOperationException("not implemented");
    }
}
