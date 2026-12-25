package com.finance.app.infrastructure.adapter.out.importing;

import com.finance.app.domain.model.IbkrTrade;
import com.finance.app.domain.model.importing.ImportDataType;
import com.finance.app.domain.port.out.ImportTarget;
import com.finance.app.domain.port.out.TradeRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

public class TradesImportTarget implements ImportTarget<List<IbkrTrade>> {
    private final TradeRepository tradeRepository;
    private final Clock clock;

    public TradesImportTarget(TradeRepository tradeRepository) {
        this(tradeRepository, Clock.systemDefaultZone());
    }

    public TradesImportTarget(TradeRepository tradeRepository, Clock clock) {
        this.tradeRepository = tradeRepository;
        this.clock = clock;
    }

    @Override public ImportDataType dataType() { return ImportDataType.TRADES; }

    @Override
    public void save(List<IbkrTrade> payload) {
        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.MILLIS);
        tradeRepository.replaceAll(payload.stream().map(t -> t.withImportedAt(now)).toList());
    }
}
