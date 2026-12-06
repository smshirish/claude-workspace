package com.finance.app.domain.port.out;

import com.finance.app.domain.model.IbkrTrade;

import java.util.List;

public interface TradeRepository {
    void replaceAll(List<IbkrTrade> trades);
    List<IbkrTrade> findAll();
}
