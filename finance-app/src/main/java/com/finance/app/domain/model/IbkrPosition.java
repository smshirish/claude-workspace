package com.finance.app.domain.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record IbkrPosition(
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
) implements java.io.Serializable {}
