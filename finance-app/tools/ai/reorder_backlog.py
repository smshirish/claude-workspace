#!/usr/bin/env python3
"""Group the Open table in docs/backlog.md by Type: feature, bug, tech-debt, process.

Stable sort: rows keep their relative order (priority) within each type.
Type is read from the right-hand end of the row, since item text may contain '|'.

Usage: python3 tools/ai/reorder_backlog.py [path/to/backlog.md]
"""
import sys
from pathlib import Path

ORDER = ["feature", "bug", "tech-debt", "process"]
SECTION = "## Open / in progress"


def row_type(row: str) -> str:
    # Row ends with: | Type | Status | Issue |
    return row.split("|")[-4].strip()


def main() -> int:
    path = Path(sys.argv[1] if len(sys.argv) > 1 else Path(__file__).resolve().parents[2] / "docs/backlog.md")
    lines = path.read_text().split("\n")

    start = lines.index(SECTION)
    # Skip to the table header and separator, then the data rows
    hdr = next(i for i in range(start, len(lines)) if lines[i].startswith("| ID |"))
    first = hdr + 2
    last = first
    while last < len(lines) and lines[last].startswith("|"):
        last += 1

    rows = lines[first:last]
    unknown = {row_type(r) for r in rows} - set(ORDER)
    if unknown:
        print(f"Unknown type(s): {', '.join(sorted(unknown))}", file=sys.stderr)
        return 1

    lines[first:last] = sorted(rows, key=lambda r: ORDER.index(row_type(r)))
    path.write_text("\n".join(lines))
    print(f"Reordered {len(rows)} rows in {path}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
