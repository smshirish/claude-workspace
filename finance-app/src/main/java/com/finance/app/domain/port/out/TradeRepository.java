package com.finance.app.domain.port.out;

import com.finance.app.domain.model.IbkrTrade;

import java.util.List;

public interface TradeRepository {
    void replaceAll(List<IbkrTrade> trades);
    List<IbkrTrade> findAll();
    /** Keeps the trades of one import next to its holdings (ADR-0002); written even when there are none. */
    void saveImportTrades(String importId, List<IbkrTrade> trades);
}
