package com.finance.app.domain.port.in;

import com.finance.app.domain.model.PortfolioView;

public interface GetPortfolioUseCase {
    PortfolioView getPortfolio();
}
