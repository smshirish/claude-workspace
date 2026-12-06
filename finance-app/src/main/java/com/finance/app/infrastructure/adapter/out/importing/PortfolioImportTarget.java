package com.finance.app.infrastructure.adapter.out.importing;

import com.finance.app.domain.model.IbkrSnapshot;
import com.finance.app.domain.model.TradeMerge;
import com.finance.app.domain.model.importing.ImportDataType;
import com.finance.app.domain.port.out.IbkrSnapshotRepository;
import com.finance.app.domain.port.out.ImportTarget;
import com.finance.app.domain.port.out.TradeRepository;

public class PortfolioImportTarget implements ImportTarget<IbkrSnapshot> {
    private final IbkrSnapshotRepository repository;
    private final TradeRepository tradeRepository;

    public PortfolioImportTarget(IbkrSnapshotRepository repository, TradeRepository tradeRepository) {
        this.repository = repository;
        this.tradeRepository = tradeRepository;
    }

    @Override public ImportDataType dataType() { return ImportDataType.PORTFOLIO; }

    @Override
    public void save(IbkrSnapshot payload) {
        repository.save(payload);
        if (!payload.trades().isEmpty()) {
            tradeRepository.replaceAll(TradeMerge.addMissing(tradeRepository.findAll(), payload.trades()));
        }
    }
}
