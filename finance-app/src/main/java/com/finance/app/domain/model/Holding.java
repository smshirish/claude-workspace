package com.finance.app.domain.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A position held on a platform such as {@code IBKR}. */
public record Holding(
        String platform,
        String symbol,
        String description,
        String assetClass,
        String currency,
        BigDecimal quantity,
        BigDecimal costBasis,
        BigDecimal markPrice,
        BigDecimal positionValue,
        BigDecimal unrealisedPnl,
        LocalDate reportDate
) implements java.io.Serializable {

    public Holding {
        if (platform == null || platform.isBlank()) {
            throw new IllegalArgumentException("Holding platform must not be blank");
        }
    }
}
