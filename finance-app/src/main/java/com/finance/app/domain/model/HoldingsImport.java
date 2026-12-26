package com.finance.app.domain.model;

import java.time.LocalDate;
import java.util.List;

/** The holdings of one import; all of them come from the same platform. */
public record HoldingsImport(String platform, LocalDate reportDate, List<Holding> holdings) {

    public HoldingsImport {
        if (platform == null || platform.isBlank()) {
            throw new IllegalArgumentException("Import platform must not be blank");
        }
        holdings = List.copyOf(holdings);
        for (Holding h : holdings) {
            if (!platform.equals(h.platform())) {
                throw new IllegalArgumentException(
                        "Holding " + h.symbol() + " has platform " + h.platform() + ", expected " + platform);
            }
        }
    }
}
