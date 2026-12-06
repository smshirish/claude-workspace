package com.finance.app.application.service;

import com.finance.app.domain.model.PortfolioView;
import com.finance.app.domain.port.in.GetPortfolioUseCase;
import com.finance.app.domain.port.in.ImportIbkrSnapshotUseCase;
import com.finance.app.domain.port.in.ImportResult;
import com.finance.app.domain.port.out.FxRateConfigRepository;
import com.finance.app.domain.port.out.IbkrFlexQueryParser;
import com.finance.app.domain.port.out.IbkrSnapshotRepository;
import com.finance.app.domain.port.out.SnapshotAwareAccountRepository;

// Stub — replace with production class when src/main/java/…/PortfolioApplicationService.java is written.
public class PortfolioApplicationService implements GetPortfolioUseCase, ImportIbkrSnapshotUseCase {

    public PortfolioApplicationService(
            SnapshotAwareAccountRepository accountRepository,
            IbkrSnapshotRepository ibkrSnapshotRepository,
            FxRateConfigRepository fxRateConfigRepository,
            IbkrFlexQueryParser ibkrFlexQueryParser) {
    }

    @Override
    public PortfolioView getPortfolio() {
        throw new UnsupportedOperationException("not implemented");
    }

    @Override
    public ImportResult importSnapshot(ImportIbkrCommand command) {
        throw new UnsupportedOperationException("not implemented");
    }
}
