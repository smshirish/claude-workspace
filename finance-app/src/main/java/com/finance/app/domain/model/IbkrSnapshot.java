package com.finance.app.domain.model;

import java.time.LocalDate;
import java.util.List;

public class IbkrSnapshot implements java.io.Serializable {

    private final LocalDate reportDate;
    private final List<IbkrPosition> positions;
    private final List<IbkrTrade> trades;
    private final List<IbkrFxRate> fxRates;

    public IbkrSnapshot(LocalDate reportDate, List<IbkrPosition> positions, List<IbkrTrade> trades) {
        this.reportDate = reportDate;
        this.positions = List.copyOf(positions);
        this.trades = List.copyOf(trades);
        this.fxRates = List.of();
    }

    public IbkrSnapshot(LocalDate reportDate, List<IbkrPosition> positions, List<IbkrTrade> trades, List<IbkrFxRate> fxRates) {
        this.reportDate = reportDate;
        this.positions = List.copyOf(positions);
        this.trades = List.copyOf(trades);
        this.fxRates = List.copyOf(fxRates);
    }

    public LocalDate reportDate() { return reportDate; }
    public List<IbkrPosition> positions() { return positions; }
    public List<IbkrTrade> trades() { return trades; }
    public List<IbkrFxRate> fxRates() { return fxRates; }
}
