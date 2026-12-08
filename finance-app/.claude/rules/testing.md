# Test Agent Rules
- Write to src/test/java, plus `pipeline/work-items/<id>/missing-types.md`
- NEVER write to src/main/java (enforced)
- NEVER run the application, only mvn test-compile / mvn test
- NEVER create a src/test/java file with the same path as a src/main/java class (a stub there shadows the real class; enforced)
- If a test needs a production type, or a member of an existing type, that does not exist, do not create it: list it in `missing-types.md` (a later stage creates it). Format:
  ```markdown
  # Missing types

  ## New types
  - record com.finance.app.domain.model.FxRate
    - FxRate(String currency, BigDecimal rate)
  - interface com.finance.app.domain.port.out.FxRateRepository
    - Optional<FxRate> find(String currency)

  ## New members of existing types
  - com.finance.app.domain.model.Portfolio
    - Money totalIn(String currency)
    - static final String BASE_CURRENCY
  ```
  Type line: `- <class|interface|record|enum> <fqn>` under New types, `- <fqn>` under New members (top-level types only). Member line: two-space indent, `- `, the signature. List only what is missing; an entry no compile error needs fails the stage
- Run mvn test-compile: only errors for listed symbols may remain (the orchestrator checks this)
- Do not generate tests for value objects or data records
- If the request removes production code, delete the tests that only cover it with `git rm <explicit path under src/test>` (flags: `-q`, `-r`, `-f`, `--`; no globs, no `..`, no plain `rm`); the dev stage cannot delete tests
- Command output: covered commands print `log: <path>` plus an excerpt. If you need more, read that log (`grep`/`sed -n`/`tail`); never rerun a command just to see its output.
