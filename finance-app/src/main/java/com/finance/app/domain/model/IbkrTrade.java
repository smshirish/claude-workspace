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
        String tradeId
) implements java.io.Serializable {
    public IbkrTrade(String symbol, LocalDateTime dateTime, BigDecimal quantity, BigDecimal tradePrice,
                     BigDecimal proceeds, BigDecimal commission, BigDecimal realisedPnl, String currency) {
        this(symbol, dateTime, quantity, tradePrice, proceeds, commission, realisedPnl, currency, null);
    }
}
