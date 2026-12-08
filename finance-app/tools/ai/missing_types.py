#!/usr/bin/env python3
"""Parse pipeline/work-items/<id>/missing-types.md and check it against javac errors (#26, ADR-0006).

  missing_types.py count MD
      Print the number of type entries (0 when MD is absent). Exit 0, or 2 on a parse error.
  missing_types.py check MD COMPILE_LOG [--src src/main/java]
      Exit 0 when the list explains the Maven compile log exactly; else print one problem
      per line and exit 1. Exit 2 on a parse error.

MD format (only these two sections are read; other lines are ignored):

  ## New types
  - <class|interface|record|enum> <fully.qualified.Name>
    - <member signature>
  ## New members of existing types
  - <fully.qualified.Name>
    - <member signature>

A member's name is the identifier before '(' (methods, constructors) or the last identifier
(constants and fields; any '= value' is dropped). Only top-level types.
"""
import argparse
import os
import re
import sys

NEW, EXISTING = "new", "existing"
SECTIONS = {"new types": NEW, "new members of existing types": EXISTING}
KINDS = ("class", "interface", "record", "enum")
FQN = r"[a-z_][\w]*(?:\.[a-z_]\w*)*\.[A-Z]\w*"
TYPE_RE = re.compile(r"^- (?:(\w+) )?(" + FQN + r")\s*$")
MEMBER_RE = re.compile(r"^\s{2,}- (.+?)\s*$")
IDENT = re.compile(r"[A-Za-z_$][\w$]*")


class ParseError(Exception):
    pass


def member_name(sig):
    if "(" in sig:
        names = IDENT.findall(sig.split("(", 1)[0])
    else:
        names = IDENT.findall(sig.split("=", 1)[0].rstrip(" ;"))
    if not names:
        raise ParseError(f"cannot read a member name from '{sig}'")
    return names[-1]


def parse(path):
    """-> list of {kind, fqn, section, members: [name]}; [] when the file is absent."""
    if not os.path.exists(path):
        return []
    types, section = [], None
    with open(path, encoding="utf-8") as f:
        for no, raw in enumerate(f, 1):
            line = raw.rstrip("\n")
            if line.startswith("#"):
                section = SECTIONS.get(line.lstrip("#").strip().lower()) if line.startswith("## ") else None
                continue
            if not line.strip():
                continue
            where = f"{path}:{no}"
            m = MEMBER_RE.match(line)
            if m:
                if section is None:
                    raise ParseError(f"{where}: member line outside the two sections")
                if not types or types[-1]["section"] != section:
                    raise ParseError(f"{where}: member line before any type line")
                types[-1]["members"].append(member_name(m.group(1)))
                continue
            if not line.startswith("- "):
                continue  # prose
            if section is None:
                raise ParseError(f"{where}: entry outside '## New types' / '## New members of existing types'")
            m = TYPE_RE.match(line)
            if not m:
                raise ParseError(f"{where}: not a type line ('- <kind> <fqn>' or '- <fqn>'): {line}")
            kind, fqn = m.groups()
            if section == NEW and kind not in KINDS:
                raise ParseError(f"{where}: new type needs a kind ({', '.join(KINDS)}): {line}")
            if section == EXISTING and kind is not None:
                raise ParseError(f"{where}: an existing type takes no kind: {line}")
            types.append({"kind": kind, "fqn": fqn, "section": section, "members": [], "line": where})
    for t in types:
        if t["section"] == EXISTING and not t["members"]:
            raise ParseError(f"{t['line']}: existing type {t['fqn']} lists no members")
    return types


HEAD_RE = re.compile(r"^(?:\[ERROR\] )?(\S.*?\.java):\[(\d+),(\d+)\] (.*?)\s*$")


def read_errors(log_path):
    """-> list of {file, line, col, msg, extra: [lines]}, de-duplicated by file:line:col."""
    errors, seen, cur = [], set(), None
    with open(log_path, encoding="utf-8", errors="replace") as f:
        for raw in f:
            line = raw.rstrip("\n")
            m = HEAD_RE.match(line)
            if m:
                file, ln, col, msg = m.groups()
                key = (file, ln, col)
                cur = None if key in seen else {"file": file, "line": ln, "col": col, "msg": msg, "extra": []}
                if cur:
                    seen.add(key)
                    errors.append(cur)
                continue
            # follow-on lines: indented, or "[ERROR]" + 2+ spaces (Maven's repeat block); "[ERROR] Failed ..." ends an error
            body = line[len("[ERROR]"):] if line.startswith("[ERROR]") else line
            indent = 2 if line.startswith("[ERROR]") else 1
            if cur is not None and body[:indent].isspace() and len(body[:indent]) == indent and body.strip():
                cur["extra"].append(body.strip())
            else:
                cur = None
    return errors


SYMBOL_RE = re.compile(r"^symbol:\s+(class|method|variable|static) ([A-Za-z_$][\w$]*)")
PKG_RE = re.compile(r"^package (\S+) does not exist$")
APPLIED_RE = re.compile(r"^(?:constructor|method) ([\w$]+) in \S+ \S+ cannot be applied to given types;?$")
SUITABLE_RE = re.compile(r"^no suitable (?:constructor|method) found for ([\w$]+)\(")


def rel(path):
    i = path.find("/src/")
    return path[i + 1:] if i >= 0 else path


def check(md, log, src):
    types = parse(md)
    new_simple = {t["fqn"].rsplit(".", 1)[1]: t for t in types if t["section"] == NEW}
    new_pkgs = {t["fqn"].rsplit(".", 1)[0] for t in new_simple.values()}
    ex_members = {}  # member name -> [(fqn, name)]
    for t in types:
        if t["section"] == EXISTING:
            for n in t["members"]:
                ex_members.setdefault(n, []).append((t["fqn"], n))
    problems, hit = [], set()

    for t in types:
        f = os.path.join(src, *t["fqn"].split(".")) + ".java"
        if t["section"] == NEW and os.path.exists(f):
            problems.append(f"entry {t['fqn']}: listed as new but {f} exists")
        if t["section"] == EXISTING and not os.path.exists(f):
            problems.append(f"entry {t['fqn']}: listed as existing but has no source file ({f})")

    for e in read_errors(log) if os.path.exists(log) else []:
        explained = False
        if "/src/main/java/" not in "/" + e["file"]:
            msg = e["msg"]
            sym = next((SYMBOL_RE.match(x) for x in e["extra"] if SYMBOL_RE.match(x)), None)
            if msg == "cannot find symbol" and sym:
                what, name = sym.groups()
                if name in new_simple and what in ("class", "variable"):
                    explained = True; hit.add(("type", name))
                elif what != "class" and name in ex_members:
                    explained = True; hit.add(("member", name))
                elif name in new_simple:
                    explained = True
            elif (m := PKG_RE.match(msg)):
                p = m.group(1)
                explained = any(q == p or q.startswith(p + ".") for q in new_pkgs)
            elif (m := APPLIED_RE.match(msg) or SUITABLE_RE.match(msg)):
                if m.group(1) in ex_members:
                    explained = True; hit.add(("member", m.group(1)))
        if not explained:
            problems.append(f"{rel(e['file'])}:{e['line']}: {e['msg']}"
                            + (f" ({'; '.join(e['extra'][:2])})" if e["extra"] else ""))

    for name, t in new_simple.items():
        if ("type", name) not in hit:
            problems.append(f"entry {t['fqn']}: no compile error references it (does it already exist?)")
    for name, owners in ex_members.items():
        if ("member", name) not in hit:
            for fqn, n in owners:
                problems.append(f"entry {fqn}.{n}: no compile error references it (does it already exist?)")
    return problems


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = ap.add_subparsers(dest="cmd", required=True)
    c = sub.add_parser("count"); c.add_argument("md")
    k = sub.add_parser("check"); k.add_argument("md"); k.add_argument("log"); k.add_argument("--src", default="src/main/java")
    a = ap.parse_args(argv)
    try:
        if a.cmd == "count":
            print(len(parse(a.md)))
            return 0
        problems = check(a.md, a.log, a.src)
    except ParseError as e:
        print(f"parse error: {e}", file=sys.stderr)
        return 2
    for p in problems:
        print(p)
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
