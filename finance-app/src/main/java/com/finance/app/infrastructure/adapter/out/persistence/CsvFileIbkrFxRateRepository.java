package com.finance.app.infrastructure.adapter.out.persistence;

import com.finance.app.domain.model.IbkrFxRate;
import com.finance.app.domain.port.out.IbkrFxRateRepository;

import java.nio.file.Path;
import java.util.List;

public class CsvFileIbkrFxRateRepository implements IbkrFxRateRepository {

    private final Path file;

    public CsvFileIbkrFxRateRepository(Path file) {
        this.file = file;
    }

    @Override
    public List<IbkrFxRate> findAll() {
        throw new UnsupportedOperationException("not implemented");
    }

    @Override
    public void replaceAll(List<IbkrFxRate> rates) {
        throw new UnsupportedOperationException("not implemented");
    }
}
