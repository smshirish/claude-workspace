package com.finance.app.domain.port.out;

import com.finance.app.domain.model.CurrencyPair;

import java.util.List;

public interface FxPairConfigRepository {

    List<CurrencyPair> load();
}
