#!/usr/bin/env python3
"""Maintain docs/backlog.md: reorder, add rows, set status.

  reorder_backlog.py [reorder]
      Group the Open table by Type (feature, bug, tech-debt, process); stable,
      so priority within a type is kept.
  reorder_backlog.py add --type T --goal G "Item text" [--status S] [--issue N]
      Append a row with the next B-<n> ID at the end of its type group
      (lowest priority). Prints the new ID.
  reorder_backlog.py status (B-<n> | --issue N) STATUS [--set-issue N]
      Set Status. done/dropped rows move to the Done / dropped table;
      open/in-progress rows move back to Open; a row that stays in its table
      keeps its position. Prints the row ID.
  reorder_backlog.py show --issue N
      Print "<ID> <type> <status>" of the one row for issue N (read-only).

Cells are read from the right-hand end of a row, since item text may contain '|'.
Global option --file PATH (default: docs/backlog.md next to this repo's tools/).
"""
import argparse
import re
import sys
from pathlib import Path

TYPES = ["feature", "bug", "tech-debt", "process"]
STATUSES = ["open", "in-progress", "done", "dropped"]
CLOSED = {"done", "dropped"}
OPEN_SECTION = "## Open / in progress"
DONE_SECTION = "## Done / dropped"
DEFAULT_FILE = Path(__file__).resolve().parents[2] / "docs/backlog.md"


class Row:
    def __init__(self, line: str):
        p = line.split("|")  # ['', ID, item..., goal, type, status, issue, '']
        self.id = p[1].strip()
        self.item = "|".join(p[2:-5]).strip()
        self.goal, self.type, self.status, self.issue = (c.strip() for c in p[-5:-1])

    def line(self) -> str:
        cells = [self.id, self.item, self.goal, self.type, self.status, self.issue]
        return "|" + "|".join(f" {c} " if c else " " for c in cells) + "|"


def table_span(lines, section):
    """Return (first, last) indices of the data rows of the table under section."""
    start = lines.index(section)
    hdr = next(i for i in range(start, len(lines)) if lines[i].startswith("| ID |"))
    first = last = hdr + 2
    while last < len(lines) and lines[last].startswith("|"):
        last += 1
    return first, last


def load(path):
    lines = path.read_text().split("\n")
    o1, o2 = table_span(lines, OPEN_SECTION)
    d1, d2 = table_span(lines, DONE_SECTION)
    return lines, [Row(l) for l in lines[o1:o2]], [Row(l) for l in lines[d1:d2]]


def save(path, lines, open_rows, done_rows):
    # Done table is below Open: replace it first so Open indices stay valid
    d1, d2 = table_span(lines, DONE_SECTION)
    lines[d1:d2] = [r.line() for r in done_rows]
    o1, o2 = table_span(lines, OPEN_SECTION)
    lines[o1:o2] = [r.line() for r in sort_by_type(open_rows)]
    path.write_text("\n".join(lines))


def sort_by_type(rows):
    bad = {r.type for r in rows} - set(TYPES)
    if bad:
        sys.exit(f"Unknown type(s): {', '.join(sorted(bad))}")
    return sorted(rows, key=lambda r: TYPES.index(r.type))


def cmd_reorder(args):
    lines, open_rows, done_rows = load(args.file)
    save(args.file, lines, open_rows, done_rows)
    print(f"Reordered {len(open_rows)} rows in {args.file}")


def cmd_add(args):
    lines, open_rows, done_rows = load(args.file)
    nums = [int(m.group(1)) for r in open_rows + done_rows if (m := re.fullmatch(r"B-(\d+)", r.id))]
    row = Row("|  |  |  |  |  |  |")
    row.id = f"B-{max(nums, default=0) + 1}"
    row.item = args.item.replace("|", "\\|")
    row.goal, row.type, row.status = args.goal, args.type, args.status
    row.issue = f"#{args.issue}" if args.issue else ""
    (done_rows if row.status in CLOSED else open_rows).append(row)
    save(args.file, lines, open_rows, done_rows)
    print(row.id)


def find_one(rows, row_id=None, issue=None):
    """The single row with this ID or issue number; exit 1 on 0 or >1 matches."""
    match = (lambda r: r.id == row_id) if row_id else (lambda r: r.issue == f"#{issue}")
    hits = [r for r in rows if match(r)]
    if len(hits) != 1:
        sys.exit(f"Expected 1 row for {row_id or '#' + str(issue)}, found {len(hits)}")
    return hits[0]


def cmd_status(args):
    lines, open_rows, done_rows = load(args.file)
    row = find_one(open_rows + done_rows, args.id, args.issue)
    in_done = any(r is row for r in done_rows)
    row.status = args.new_status
    if args.set_issue:
        row.issue = f"#{args.set_issue}"
    if (row.status in CLOSED) != in_done:  # belongs in the other table: move it
        open_rows = [r for r in open_rows if r is not row]
        done_rows = [r for r in done_rows if r is not row]
        (done_rows if row.status in CLOSED else open_rows).append(row)
    save(args.file, lines, open_rows, done_rows)
    print(row.id)


def cmd_show(args):
    _, open_rows, done_rows = load(args.file)
    row = find_one(open_rows + done_rows, issue=args.issue)
    print(row.id, row.type, row.status)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--file", type=Path, default=DEFAULT_FILE)
    sub = ap.add_subparsers(dest="cmd")

    sub.add_parser("reorder").set_defaults(fn=cmd_reorder)

    a = sub.add_parser("add")
    a.add_argument("item")
    a.add_argument("--type", required=True, choices=TYPES)
    a.add_argument("--goal", required=True, help="milestone, e.g. G-A1, or 'process'")
    a.add_argument("--status", default="open", choices=STATUSES)
    a.add_argument("--issue", type=int)
    a.set_defaults(fn=cmd_add)

    s = sub.add_parser("status")
    who = s.add_mutually_exclusive_group(required=True)
    who.add_argument("id", nargs="?", help="row ID, e.g. B-31")
    who.add_argument("--issue", type=int, help="find the row by issue number")
    s.add_argument("new_status", choices=STATUSES)
    s.add_argument("--set-issue", type=int, help="also set the Issue cell")
    s.set_defaults(fn=cmd_status)

    sh = sub.add_parser("show")
    sh.add_argument("--issue", type=int, required=True)
    sh.set_defaults(fn=cmd_show)

    args = ap.parse_args()
    (getattr(args, "fn", None) or cmd_reorder)(args)


if __name__ == "__main__":
    main()
