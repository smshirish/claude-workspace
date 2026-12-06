package com.finance.app.infrastructure.adapter.out.importing;

import com.finance.app.domain.model.importing.AccountImport;
import com.finance.app.domain.model.importing.ImportDataType;
import com.finance.app.domain.model.importing.ParseResult;
import com.finance.app.domain.port.out.ImportFormatPlugin;

import java.time.Clock;

public class FinanceAppAccountsCsvPlugin implements ImportFormatPlugin<AccountImport> {

    public FinanceAppAccountsCsvPlugin(Clock clock) {
        throw new UnsupportedOperationException("not implemented");
    }

    @Override public ImportDataType dataType() { throw new UnsupportedOperationException("not implemented"); }
    @Override public String formatName() { throw new UnsupportedOperationException("not implemented"); }
    @Override public boolean detects(String content) { throw new UnsupportedOperationException("not implemented"); }
    @Override public ParseResult parse(String content) { throw new UnsupportedOperationException("not implemented"); }
    @Override public AccountImport map(ParseResult parsed) { throw new UnsupportedOperationException("not implemented"); }
}
