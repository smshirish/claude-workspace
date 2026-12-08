# Missing types

## New types
- record com.finance.app.domain.model.FxQuote
  - FxQuote(String currency, int rate)
- class com.finance.app.domain.model.Ticker
  - static Ticker of(String symbol)
- interface com.finance.app.domain.port.out.quote.QuoteRepository
  - Optional<FxQuote> find(String currency)

## New members of existing types
- com.finance.app.domain.model.BankAccount
  - BankAccount(String name)
  - BigDecimal balanceIn(String currency)
