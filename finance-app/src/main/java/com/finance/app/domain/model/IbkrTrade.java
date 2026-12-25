package com.finance.app.domain.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record IbkrTrade(
        String symbol,
        LocalDateTime dateTime,
        BigDecimal quantity,
        BigDecimal tradePrice,
        BigDecimal proceeds,
        BigDecimal commission,
        BigDecimal realisedPnl,
        String currency,
        String tradeId,
        LocalDateTime importedAt
) implements java.io.Serializable {
    public IbkrTrade(String symbol, LocalDateTime dateTime, BigDecimal quantity, BigDecimal tradePrice,
                     BigDecimal proceeds, BigDecimal commission, BigDecimal realisedPnl, String currency) {
        this(symbol, dateTime, quantity, tradePrice, proceeds, commission, realisedPnl, currency, null);
    }

    public IbkrTrade(String symbol, LocalDateTime dateTime, BigDecimal quantity, BigDecimal tradePrice,
                     BigDecimal proceeds, BigDecimal commission, BigDecimal realisedPnl, String currency, String tradeId) {
        this(symbol, dateTime, quantity, tradePrice, proceeds, commission, realisedPnl, currency, tradeId, null);
    }

    public IbkrTrade withImportedAt(LocalDateTime importedAt) {
        return new IbkrTrade(symbol, dateTime, quantity, tradePrice, proceeds, commission, realisedPnl, currency, tradeId, importedAt);
    }
}
