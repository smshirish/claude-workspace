#!/usr/bin/env python3
"""Keep docs/project/changelog.md in step with a work item's pipeline status.

  features_status.py start <issue#> [--root DIR]   Status -> "work started"
  features_status.py done  <issue#> [--root DIR]   Status -> "done"

The row is found by Work item "#<issue#>" and added at the end of the table if
missing: # = "—", Feature = request.md **Title:**, Goal = backlog row's Goal.
Only backlog rows of type feature or bug get a row; other types: no change, exit 0.
Errors (no change, exit 1): no or several backlog rows for the issue, several
features rows for it, no **Title:** line. Writes only if the text changed.
Cells are read from the right-hand end of a row, since Notes may contain '|'.
"""
import argparse
import re
import sys
from pathlib import Path

sys.dont_write_bytecode = True  # no __pycache__ in tools/ai: stage commits use git add -A
sys.path.insert(0, str(Path(__file__).resolve().parent))
from backlog import find_one, load  # noqa: E402

STATUS = {"start": "work started", "done": "done"}
FEATURE_TYPES = {"feature", "bug"}
HEADER = "| # |"


def table_rows(lines):
    """Indices of the features table's data rows."""
    hdr = next(i for i, l in enumerate(lines) if l.startswith(HEADER))
    first = last = hdr + 2
    while last < len(lines) and lines[last].startswith("|"):
        last += 1
    return range(first, last), last


def request_doc(root, issue):
    """docs/work-items/<NNN>-<slug>/request.md, NNN = issue number padded to 3 digits."""
    new = sorted((root / "docs/work-items").glob(f"{int(issue):03d}-*/request.md"))
    return new[0] if new else root / f"docs/work-items/{int(issue):03d}-*/request.md"


def title(request: Path) -> str:
    if request.is_file():
        for line in request.read_text().splitlines():
            m = re.match(r"^\*\*Title:\*\*\s*(.+)$", line)
            if m:
                return m.group(1).strip()
    sys.exit(f"No **Title:** line in {request}")


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("action", choices=STATUS)
    ap.add_argument("issue", type=int)
    ap.add_argument("--root", type=Path, default=Path(__file__).resolve().parents[2],
                    help="finance-app directory (default: the one holding this tools/)")
    args = ap.parse_args()
    root, issue, status = args.root, args.issue, STATUS[args.action]

    _, open_rows, done_rows = load(root / "docs/project/backlog.md")
    item = find_one(open_rows + done_rows, issue=issue)
    if item.type not in FEATURE_TYPES:
        print(f"n/a ({item.type})")
        return

    path = root / "docs/project/changelog.md"
    text = path.read_text()
    lines = text.split("\n")
    rows, end = table_rows(lines)
    hits = [i for i in rows if lines[i].split("|")[-3].strip() == f"#{issue}"]
    if len(hits) > 1:
        sys.exit(f"Expected at most 1 features row for #{issue}, found {len(hits)}")
    if hits:
        cells = lines[hits[0]].split("|")
        cells[-2] = f" {status} "
        lines[hits[0]] = "|".join(cells)
    else:
        feature = title(request_doc(root, issue)).replace("|", "\\|")
        lines.insert(end, f"| — | {feature} | | {item.goal} | #{issue} | {status} |")

    new = "\n".join(lines)
    if new == text:
        print(f"unchanged ({status})")
    else:
        path.write_text(new)
        print(status)


if __name__ == "__main__":
    main()
