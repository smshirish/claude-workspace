package com.finance.app.domain.port.in;

import java.io.InputStream;

public interface ImportAccountsUseCase {

    Object importAccounts(ImportAccountsCommand command);

    record ImportAccountsCommand(InputStream fileContent, String fileName) {}
}
