package com.finance.app.domain.port.out;

import com.finance.app.domain.model.FxRates;

public interface FxRateConfigRepository {
    FxRates load();
}
