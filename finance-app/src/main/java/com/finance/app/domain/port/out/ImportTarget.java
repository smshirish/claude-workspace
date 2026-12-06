package com.finance.app.domain.port.out;

import com.finance.app.domain.model.importing.ImportDataType;

public interface ImportTarget<D> {
    ImportDataType dataType();
    void save(D payload);
}
