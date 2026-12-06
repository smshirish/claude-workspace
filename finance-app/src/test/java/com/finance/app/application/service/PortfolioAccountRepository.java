package com.finance.app.application.service;

import com.finance.app.domain.model.BankAccount;
import com.finance.app.domain.port.out.SnapshotAwareAccountRepository;

import java.util.List;

interface PortfolioAccountRepository extends SnapshotAwareAccountRepository {
    List<BankAccount> findLatestPerAccount();
}
