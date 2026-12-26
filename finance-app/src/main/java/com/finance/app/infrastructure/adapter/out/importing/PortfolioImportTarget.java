package com.finance.app.infrastructure.adapter.out.importing;

import com.finance.app.domain.model.IbkrFxRateMerge;
import com.finance.app.domain.model.HoldingsImport;
import com.finance.app.domain.model.IbkrSnapshot;
import com.finance.app.domain.model.TradeMerge;
import com.finance.app.domain.model.importing.ImportDataType;
import com.finance.app.domain.port.out.IbkrFxRateRepository;
import com.finance.app.domain.port.out.HoldingsRepository;
import com.finance.app.domain.port.out.ImportTarget;
import com.finance.app.domain.port.out.TradeRepository;

import com.finance.app.domain.model.IbkrTrade;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

public class PortfolioImportTarget implements ImportTarget<IbkrSnapshot> {
    private final HoldingsRepository holdingsRepository;
    private final TradeRepository tradeRepository;
    private final IbkrFxRateRepository fxRateRepository;

    private final Clock clock;

    public PortfolioImportTarget(HoldingsRepository holdingsRepository, TradeRepository tradeRepository, IbkrFxRateRepository fxRateRepository) {
        this(holdingsRepository, tradeRepository, fxRateRepository, Clock.systemDefaultZone());
    }

    public PortfolioImportTarget(HoldingsRepository holdingsRepository, TradeRepository tradeRepository, IbkrFxRateRepository fxRateRepository, Clock clock) {
        this.holdingsRepository = holdingsRepository;
        this.tradeRepository = tradeRepository;
        this.fxRateRepository = fxRateRepository;
        this.clock = clock;
    }

    @Override public ImportDataType dataType() { return ImportDataType.PORTFOLIO; }

    @Override
    public void save(IbkrSnapshot payload) {
        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.MILLIS);
        String id = holdingsRepository.save(
                new HoldingsImport(IbkrSnapshot.PLATFORM, payload.reportDate(), payload.positions()), now);
        tradeRepository.saveImportTrades(id, payload.trades());
        if (!payload.trades().isEmpty()) {
            List<IbkrTrade> stamped = payload.trades().stream().map(t -> t.withImportedAt(now)).toList();
            tradeRepository.replaceAll(TradeMerge.addMissing(tradeRepository.findAll(), stamped));
        }
        if (!payload.fxRates().isEmpty()) {
            fxRateRepository.replaceAll(IbkrFxRateMerge.merge(fxRateRepository.findAll(), payload.fxRates()));
        }
    }
}
