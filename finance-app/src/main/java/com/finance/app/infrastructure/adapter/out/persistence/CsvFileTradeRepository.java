package com.finance.app.infrastructure.adapter.out.persistence;

import com.finance.app.domain.model.IbkrTrade;
import com.finance.app.domain.port.out.TradeRepository;

import java.nio.file.Path;
import java.util.List;

public class CsvFileTradeRepository implements TradeRepository {
    public CsvFileTradeRepository(Path file) {}

    @Override public void replaceAll(List<IbkrTrade> trades) { throw new UnsupportedOperationException("not implemented"); }
    @Override public List<IbkrTrade> findAll() { throw new UnsupportedOperationException("not implemented"); }
}
