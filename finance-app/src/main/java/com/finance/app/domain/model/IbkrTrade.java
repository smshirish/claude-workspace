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
        String currency
) implements java.io.Serializable {}
