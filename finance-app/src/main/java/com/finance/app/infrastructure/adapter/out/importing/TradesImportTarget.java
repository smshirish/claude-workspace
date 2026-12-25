package com.finance.app.infrastructure.adapter.out.importing;

import com.finance.app.domain.model.IbkrTrade;
import com.finance.app.domain.model.importing.ImportDataType;
import com.finance.app.domain.port.out.ImportTarget;
import com.finance.app.domain.port.out.TradeRepository;

import java.time.Clock;
import java.util.List;

public class TradesImportTarget implements ImportTarget<List<IbkrTrade>> {
    private final TradeRepository tradeRepository;

    public TradesImportTarget(TradeRepository tradeRepository) {
        this.tradeRepository = tradeRepository;
    }

    public TradesImportTarget(TradeRepository tradeRepository, Clock clock) {
        this.tradeRepository = tradeRepository;
    }

    @Override public ImportDataType dataType() { return ImportDataType.TRADES; }

    @Override public void save(List<IbkrTrade> payload) { tradeRepository.replaceAll(payload); }
}
