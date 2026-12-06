package com.finance.app.domain.port.out;

import com.finance.app.domain.model.importing.ImportDataType;
import com.finance.app.domain.model.importing.ParseResult;

public interface ImportFormatPlugin<D> {
    ImportDataType dataType();
    String formatName();
    boolean detects(String content);
    ParseResult parse(String content);
    D map(ParseResult parsed);
}
