package com.finance.app.infrastructure.adapter.out.importing;

import com.finance.app.domain.model.IbkrFxRateMerge;
import com.finance.app.domain.model.IbkrSnapshot;
import com.finance.app.domain.model.TradeMerge;
import com.finance.app.domain.model.importing.ImportDataType;
import com.finance.app.domain.port.out.IbkrFxRateRepository;
import com.finance.app.domain.port.out.IbkrSnapshotRepository;
import com.finance.app.domain.port.out.ImportTarget;
import com.finance.app.domain.port.out.TradeRepository;

import com.finance.app.domain.model.IbkrTrade;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

public class PortfolioImportTarget implements ImportTarget<IbkrSnapshot> {
    private final IbkrSnapshotRepository repository;
    private final TradeRepository tradeRepository;
    private final IbkrFxRateRepository fxRateRepository;

    private final Clock clock;

    public PortfolioImportTarget(IbkrSnapshotRepository repository, TradeRepository tradeRepository, IbkrFxRateRepository fxRateRepository) {
        this(repository, tradeRepository, fxRateRepository, Clock.systemDefaultZone());
    }

    public PortfolioImportTarget(IbkrSnapshotRepository repository, TradeRepository tradeRepository, IbkrFxRateRepository fxRateRepository, Clock clock) {
        this.repository = repository;
        this.tradeRepository = tradeRepository;
        this.fxRateRepository = fxRateRepository;
        this.clock = clock;
    }

    @Override public ImportDataType dataType() { return ImportDataType.PORTFOLIO; }

    @Override
    public void save(IbkrSnapshot payload) {
        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.MILLIS);
        repository.save(payload, now);
        if (!payload.trades().isEmpty()) {
            List<IbkrTrade> stamped = payload.trades().stream().map(t -> t.withImportedAt(now)).toList();
            tradeRepository.replaceAll(TradeMerge.addMissing(tradeRepository.findAll(), stamped));
        }
        if (!payload.fxRates().isEmpty()) {
            fxRateRepository.replaceAll(IbkrFxRateMerge.merge(fxRateRepository.findAll(), payload.fxRates()));
        }
    }
}
