#!/usr/bin/env python3
"""B-36: tell whether a skeleton's changed lines in a Java file only widen record headers.

Adding a record component has to edit the record's header line(s), which the skeleton stage's
additions-only check (orchestrate.sh, FR-5) would reject. A changed or deleted line is allowed only if
it lies in a record header (`record Name(...) {` or `{}`) of the old file, and that record's component
list in the new file starts with the old list and continues with `,` (components appended, none changed).

Usage: record_widen.py OLD_FILE NEW_FILE  → exit 0 if every removed line is such a widening, else 1
(prints the first offending old line number).
"""
import difflib
import re
import sys

HEADER = re.compile(r'\brecord\s+(\w+)\s*(?:<[^>]*>)?\s*\(')


def headers(text):
    """{name: (first_line, last_line, components)} for each record header; lines are 0-based."""
    out = {}
    for m in HEADER.finditer(text):
        depth, i = 1, m.end()
        while i < len(text) and depth:
            depth += {'(': 1, ')': -1}.get(text[i], 0)
            i += 1
        if depth:
            continue
        comps = text[m.end():i - 1]
        j = i
        while j < len(text) and text[j] in ' \t\r\n':
            j += 1
        if j < len(text) and text[j] == '{':
            k = j + 1
            while k < len(text) and text[k] in ' \t':
                k += 1
            end = k if k < len(text) and text[k] == '}' else j
        else:
            end = i - 1
        out[m.group(1)] = (text.count('\n', 0, m.start()), text.count('\n', 0, end), comps)
    return out


def norm(s):
    return re.sub(r'\s+', '', s)


def widened(old_comps, new_comps):
    o, n = norm(old_comps), norm(new_comps)
    return n.startswith(o) and len(n) > len(o) and (o == '' or n[len(o)] == ',')


def check(old, new):
    old_h, new_h = headers(old), headers(new)
    spans = [(a, b) for name, (a, b, c) in old_h.items()
             if name in new_h and widened(c, new_h[name][2])]
    sm = difflib.SequenceMatcher(None, old.splitlines(), new.splitlines(), autojunk=False)
    for tag, i1, i2, _, _ in sm.get_opcodes():
        if tag in ('replace', 'delete'):
            for ln in range(i1, i2):
                if not any(a <= ln <= b for a, b in spans):
                    return ln + 1
    return 0


def main(argv):
    if len(argv) != 3:
        print(__doc__.strip().splitlines()[-2], file=sys.stderr)
        return 2
    with open(argv[1]) as f:
        old = f.read()
    with open(argv[2]) as f:
        new = f.read()
    bad = check(old, new)
    if bad:
        print(f'line {bad}: not a record header widening')
        return 1
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv))
