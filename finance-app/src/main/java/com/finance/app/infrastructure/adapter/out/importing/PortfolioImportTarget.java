package com.finance.app.infrastructure.adapter.out.importing;

import com.finance.app.domain.model.IbkrFxRateMerge;
import com.finance.app.domain.model.IbkrSnapshot;
import com.finance.app.domain.model.TradeMerge;
import com.finance.app.domain.model.importing.ImportDataType;
import com.finance.app.domain.port.out.IbkrFxRateRepository;
import com.finance.app.domain.port.out.IbkrSnapshotRepository;
import com.finance.app.domain.port.out.ImportTarget;
import com.finance.app.domain.port.out.TradeRepository;

import java.time.Clock;

public class PortfolioImportTarget implements ImportTarget<IbkrSnapshot> {
    private final IbkrSnapshotRepository repository;
    private final TradeRepository tradeRepository;
    private final IbkrFxRateRepository fxRateRepository;

    public PortfolioImportTarget(IbkrSnapshotRepository repository, TradeRepository tradeRepository, IbkrFxRateRepository fxRateRepository) {
        this.repository = repository;
        this.tradeRepository = tradeRepository;
        this.fxRateRepository = fxRateRepository;
    }

    public PortfolioImportTarget(IbkrSnapshotRepository repository, TradeRepository tradeRepository, IbkrFxRateRepository fxRateRepository, Clock clock) {
        this.repository = repository;
        this.tradeRepository = tradeRepository;
        this.fxRateRepository = fxRateRepository;
    }

    @Override public ImportDataType dataType() { return ImportDataType.PORTFOLIO; }

    @Override
    public void save(IbkrSnapshot payload) {
        repository.save(payload);
        if (!payload.trades().isEmpty()) {
            tradeRepository.replaceAll(TradeMerge.addMissing(tradeRepository.findAll(), payload.trades()));
        }
        if (!payload.fxRates().isEmpty()) {
            fxRateRepository.replaceAll(IbkrFxRateMerge.merge(fxRateRepository.findAll(), payload.fxRates()));
        }
    }
}
