package com.finance.app.domain.port.in;

import com.finance.app.domain.model.ImportRecord;
import java.util.List;

public interface GetAccountImportsUseCase {
	List<ImportRecord> getAccountImports();
}
