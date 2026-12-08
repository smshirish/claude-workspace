#!/usr/bin/env bash
# Zero-cost test of tools/ai/missing_types.py (#26, FR-3a). Logs in fixtures/missing-types/ are real
# `mvn -q -B test-compile` output (paths made relative), so Maven's duplicated error block is covered.
# Usage: tools/ai/tests/test-missing-types.sh   (from anywhere). Exit 0 iff every check passes.
set -euo pipefail

SRC=$(cd "$(dirname "$0")/../../.." && pwd)
T="$SRC/tools/ai/missing_types.py"
F="$SRC/tools/ai/tests/fixtures/missing-types"
TMP=$(mktemp -d); trap 'rm -rf "$TMP"' EXIT
N=0
ok()   { N=$((N + 1)); }
fail() { echo "FAIL: $*" >&2; exit 1; }
# run <args...>: sets OUT and RC
run() { RC=0; OUT=$(cd "$SRC" && python3 "$T" "$@" 2>&1) || RC=$?; }
expect_rc() { [[ "$RC" == "$1" ]] && ok || fail "$2: rc $RC, want $1 — $OUT"; }
expect_out() { grep -qF -- "$1" <<<"$OUT" && ok || fail "$2: output lacks '$1' — $OUT"; }
expect_no()  { ! grep -qF -- "$1" <<<"$OUT" && ok || fail "$2: output has '$1' — $OUT"; }
md() { printf '%s\n' "$@" > "$TMP/m.md"; }

# 1. valid list explains the real log (new record, new class via static call, new package, existing overload + method)
run check "$F/valid.md" "$F/valid.log"
expect_rc 0 "1 valid"; [[ -z "$OUT" ]] && ok || fail "1 valid: unexpected output $OUT"

# 2-4. unlisted typo and incompatible types are named, each once despite Maven's duplicate block
run check "$F/valid.md" "$F/mixed.log"
expect_rc 1 "2 mixed"
expect_out "ProbeTest.java:9: cannot find symbol (symbol:   method balanc()" "3 typo named with file:line"
expect_out "ProbeTest.java:9: incompatible types" "4 incompatible types named"
[[ $(grep -c 'balanc()' <<<"$OUT") == 1 ]] && ok || fail "4 duplicate error reported twice"
expect_no "Failed to execute" "4 Maven summary not glued to an error"

# 5. syntax errors are unexplained, and every entry is then unmatched
run check "$F/valid.md" "$F/syntax.log"
expect_rc 1 "5 syntax"; expect_out "illegal start of expression" "5 syntax named"
expect_out "entry com.finance.app.domain.model.FxQuote: no compile error" "5 entries unmatched"

# 6. listed existing member that no error names
cp "$F/valid.md" "$TMP/m.md"; printf '  - void close()\n' >> "$TMP/m.md"
run check "$TMP/m.md" "$F/valid.log"
expect_rc 1 "6 stale member"; expect_out "entry com.finance.app.domain.model.BankAccount.close: no compile error references it" "6 named"

# 7. existence: new type with a source file, existing type without one
mkdir -p "$TMP/src/com/finance/app/domain/model"; touch "$TMP/src/com/finance/app/domain/model/FxQuote.java"
run check "$F/valid.md" "$F/valid.log" --src "$TMP/src"
expect_rc 1 "7 new exists"; expect_out "entry com.finance.app.domain.model.FxQuote: listed as new but" "7 new exists named"
expect_out "entry com.finance.app.domain.model.BankAccount: listed as existing but has no source file" "7 existing missing named"

# 8. static call on a new type (symbol: variable Ticker) covers it; no-suitable-constructor covers an overload
run check "$F/valid.md" "$F/valid.log"
expect_no "Ticker" "8 static use covers new type"; expect_no "BankAccount.BankAccount" "8 constructor overload covered"

# 9. a compile log that compiles (empty) leaves every entry unmatched
: > "$TMP/empty.log"
run check "$F/valid.md" "$TMP/empty.log"
expect_rc 1 "9 compiles"; [[ $(grep -c '^entry ' <<<"$OUT") == 5 ]] && ok || fail "9 want 5 unmatched entries — $OUT"

# 10. parse errors -> exit 2 (check and count)
md "## New types" "  - void f()";                                     run count "$TMP/m.md"; expect_rc 2 "10 member before type"
md "## New types" "- struct com.x.Foo";                               run count "$TMP/m.md"; expect_rc 2 "10 unknown kind"
md "## New types" "- com.x.Foo";                                      run count "$TMP/m.md"; expect_rc 2 "10 new type without kind"
md "## New members of existing types" "- com.x.Foo";                  run count "$TMP/m.md"; expect_rc 2 "10 existing without members"
md "## New members of existing types" "- class com.x.Foo" "  - int f()"; run count "$TMP/m.md"; expect_rc 2 "10 existing with kind"
md "## Other" "- class com.x.Foo";                                    run count "$TMP/m.md"; expect_rc 2 "10 entry under wrong heading"
md "## New types" "- class com.x.Foo" "  - void f()";                 run check "$TMP/m.md" "$TMP/empty.log"
expect_rc 1 "10 good parse reaches check"
md "## New types" "- class com.x.foo";                                run check "$TMP/m.md" "$TMP/empty.log"; expect_rc 2 "10 bad fqn in check"

# 11. count: absent file, headings only, real list
run count "$TMP/absent.md";  expect_rc 0 "11 absent"; [[ "$OUT" == 0 ]] && ok || fail "11 absent count $OUT"
md "# Missing types" "" "## New types" "" "## New members of existing types"
run count "$TMP/m.md"; [[ "$RC/$OUT" == 0/0 ]] && ok || fail "11 headings only: $RC/$OUT"
run count "$F/valid.md"; [[ "$RC/$OUT" == 0/4 ]] && ok || fail "11 valid count: $RC/$OUT"

# 12. member names: constant with value, generic return, constructor
md "## New members of existing types" "- com.x.Foo" '  - static final String BASE = "CHF";' "  - Map<String, List<Foo>> all(int n)" "  - Foo(String a)"
{ for n in BASE all; do printf '[ERROR] src/test/java/X.java:[1,%s] cannot find symbol\n  symbol:   variable %s\n' "${#n}" "$n"; done
  printf '[ERROR] src/test/java/X.java:[2,1] constructor Foo in class com.x.Foo cannot be applied to given types;\n  required: no arguments\n'
} > "$TMP/n.log"
mkdir -p "$TMP/src/com/x"; touch "$TMP/src/com/x/Foo.java"
run check "$TMP/m.md" "$TMP/n.log" --src "$TMP/src"; expect_rc 0 "12 member names"

# 13. 150 errors are all read (no cap in the parser)
md "## New types" "- class com.x.Foo"
for i in $(seq 1 150); do printf '[ERROR] src/test/java/X.java:[%s,1] cannot find symbol\n  symbol:   class Foo\n' "$i"; done > "$TMP/many.log"
printf '[ERROR] src/test/java/X.java:[151,1] not a statement\n' >> "$TMP/many.log"
run check "$TMP/m.md" "$TMP/many.log" --src "$TMP/src"; expect_rc 1 "13 150 errors"; expect_out "X.java:151: not a statement" "13 last error seen"

# 14. an error in a src/main/java file is never explained
printf '[ERROR] /abs/src/main/java/com/x/Foo.java:[3,1] cannot find symbol\n  symbol:   class Foo\n' > "$TMP/main.log"
run check "$TMP/m.md" "$TMP/main.log" --src "$TMP/src"; expect_out "src/main/java/com/x/Foo.java:3" "14 main error unexplained"

echo "test-missing-types: $N checks passed"
