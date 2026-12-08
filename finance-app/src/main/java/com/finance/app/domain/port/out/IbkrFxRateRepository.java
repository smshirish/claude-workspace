package com.finance.app.domain.port.out;

import com.finance.app.domain.model.IbkrFxRate;

import java.util.List;

public interface IbkrFxRateRepository {

    List<IbkrFxRate> findAll();

    void replaceAll(List<IbkrFxRate> rates);
}
