package com.finance.app.domain.port.in;

import com.finance.app.domain.model.ImportRecord;
import com.finance.app.domain.model.PortfolioView;

import java.util.List;

public interface GetPortfolioUseCase {
    PortfolioView getPortfolio();
    PortfolioView getPortfolio(String importId);
    List<ImportRecord> getPortfolioImports();
}
