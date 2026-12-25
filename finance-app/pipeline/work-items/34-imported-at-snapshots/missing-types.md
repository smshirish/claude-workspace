# Missing types

## New types
- record com.finance.app.domain.model.ImportRecord
  - ImportRecord(String id, LocalDate date, LocalDateTime importedAt)
- class com.finance.app.domain.model.ImportSelection
  - static List<ImportRecord> order(List<ImportRecord> imports)
  - static Optional<ImportRecord> defaultOf(List<ImportRecord> imports)
  - static ImportSelection resolve(List<ImportRecord> imports, String importId, LocalDate asOfDate)
  - ImportRecord selected()
  - boolean isDefault()
- interface com.finance.app.domain.port.in.GetAccountImportsUseCase
  - List<ImportRecord> getAccountImports()

## New members of existing types
- com.finance.app.domain.model.IbkrTrade
  - LocalDateTime importedAt()
  - IbkrTrade withImportedAt(LocalDateTime importedAt)
- com.finance.app.domain.port.out.IbkrSnapshotRepository
  - void save(IbkrSnapshot snapshot, LocalDateTime importedAt)
  - List<ImportRecord> findAllImports()
  - Optional<IbkrSnapshot> findByImportId(String importId)
- com.finance.app.domain.port.out.SnapshotAwareAccountRepository
  - void saveSnapshot(List<BankAccount> accounts, LocalDate asOfDate, LocalDateTime importedAt)
  - List<ImportRecord> findAllImports()
  - List<BankAccount> findByImportId(String importId)
- com.finance.app.domain.port.in.GetPortfolioUseCase
  - PortfolioView getPortfolio(String importId)
  - List<ImportRecord> getPortfolioImports()
- com.finance.app.domain.port.in.SnapshotAwareGetAllAccountsUseCase
  - List<BankAccount> getAllAccountsForImport(AccountSortCriteria sort, String importId)
- com.finance.app.domain.port.in.SnapshotAwareFilterAccountsUseCase
  - List<BankAccount> filterAccountsForImport(AccountFilterCriteria criteria, String importId)
- com.finance.app.infrastructure.adapter.out.importing.AccountsImportTarget
  - AccountsImportTarget(SnapshotAwareAccountRepository snapshotRepo, AnonymisationMappingRepository mappingRepo, Clock clock)
- com.finance.app.infrastructure.adapter.out.importing.PortfolioImportTarget
  - PortfolioImportTarget(IbkrSnapshotRepository repository, TradeRepository tradeRepository, IbkrFxRateRepository fxRateRepository, Clock clock)
- com.finance.app.infrastructure.adapter.out.importing.TradesImportTarget
  - TradesImportTarget(TradeRepository tradeRepository, Clock clock)
