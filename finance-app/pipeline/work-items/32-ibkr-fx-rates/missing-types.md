# Missing types

## New types
- record com.finance.app.domain.model.IbkrFxRate
  - IbkrFxRate(String fromCurrency, String toCurrency, LocalDate date, BigDecimal rate)
  - String pair()
- record com.finance.app.domain.model.CurrencyPair
  - CurrencyPair(String from, String to)
  - static CurrencyPair parse(String value)
- class com.finance.app.domain.model.IbkrFxRateMerge
  - static List<IbkrFxRate> merge(List<IbkrFxRate> stored, List<IbkrFxRate> incoming)
- class com.finance.app.domain.exception.InvalidFxPairConfigException
  - InvalidFxPairConfigException(String message)
- interface com.finance.app.domain.port.out.FxPairConfigRepository
  - List<CurrencyPair> load()
- interface com.finance.app.domain.port.out.IbkrFxRateRepository
  - List<IbkrFxRate> findAll()
  - void replaceAll(List<IbkrFxRate> rates)
- class com.finance.app.infrastructure.adapter.out.persistence.YamlFxPairConfigRepository
  - YamlFxPairConfigRepository(Path file)
- class com.finance.app.infrastructure.adapter.out.persistence.CsvFileIbkrFxRateRepository
  - CsvFileIbkrFxRateRepository(Path file)

## New members of existing types
- com.finance.app.domain.model.IbkrSnapshot
  - IbkrSnapshot(LocalDate reportDate, List<IbkrPosition> positions, List<IbkrTrade> trades, List<IbkrFxRate> fxRates)
  - List<IbkrFxRate> fxRates()
- com.finance.app.domain.model.FxRates
  - FxRates withIbkrRates(List<IbkrFxRate> rates)
  - LocalDate date()
- com.finance.app.domain.model.PortfolioView
  - IbkrHoldingRow(..existing components.., LocalDate fxRateDate)
  - RealisedPnlRow(..existing components.., LocalDate fxRateDate)
  - LocalDate fxRateDate()
- com.finance.app.application.service.PortfolioApplicationService
  - PortfolioApplicationService(SnapshotAwareAccountRepository accounts, IbkrSnapshotRepository ibkr, FxRateConfigRepository fx, TradeRepository trades, IbkrFxRateRepository ibkrFxRates)
- com.finance.app.infrastructure.adapter.out.importing.IbkrFlexQueryPlugin
  - IbkrFlexQueryPlugin(FxPairConfigRepository pairs)
- com.finance.app.infrastructure.adapter.out.importing.PortfolioImportTarget
  - PortfolioImportTarget(IbkrSnapshotRepository snapshots, TradeRepository trades, IbkrFxRateRepository fxRates)

## Notes

`date()` is a new last component of the nested record `FxRates.RateResult` (keep the 2-arg constructor).
`fxRateDate` is a new last component of the nested records `PortfolioView.IbkrHoldingRow` and `PortfolioView.RealisedPnlRow`.
Existing main code calls the old row constructors, so it must keep compiling.
