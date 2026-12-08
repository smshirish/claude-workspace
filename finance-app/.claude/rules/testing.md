# Test Agent Rules
- Write to src/test/java, plus new compile skeletons in src/main/java (below)
- NEVER edit or overwrite an existing src/main/java file (enforced: only files not in HEAD may be written)
- NEVER run the application, only mvn test
- NEVER create a src/test/java file with the same path as a src/main/java class (a stub there shadows the real class; enforced)
- If a test requires a type that doesn't exist, create a compile skeleton in src/main/java with the Write tool: interface, record, enum or class with the signatures the design names; method bodies only `throw new UnsupportedOperationException("not implemented")`; no logic, no Spring wiring beyond annotations the design names. Tests must then fail at runtime, not at compile time
- Do not generate tests for value objects or data records
- Command output: covered commands print `log: <path>` plus an excerpt. If you need more, read that log (`grep`/`sed -n`/`tail`); never rerun a command just to see its output.
