#!/usr/bin/env python3
"""Run a command unchanged, write its full output to a log, print the log path and an excerpt.

Usage: runlog.py -- <argv...>        (inserted by runlog-hook.sh; see docs/adr/0004)
Exit code: the command's own; 127 if it cannot start; 128+n if killed by signal n.
"""
import datetime
import os
import re
import shlex
import signal
import subprocess
import sys
from pathlib import Path

FA = Path(__file__).resolve().parent.parent.parent  # finance-app
KEEP = 50
LIMIT = 1800  # excerpt chars; + the log line stays under BASH_MAX_OUTPUT_LENGTH=2000
ANSI = re.compile(r"\x1b\[[0-9;?]*[A-Za-z]")


def log_dir() -> Path:
    item = os.environ.get("RUNLOG_WORK_ITEM", "").strip()
    d = FA / "pipeline" / "work-items" / item / "logs" if item else FA / "pipeline" / "logs"
    d.mkdir(parents=True, exist_ok=True)
    return d


def log_path(d: Path, argv: list) -> Path:
    words = [w for w in argv if not w.startswith("-")]
    if words and words[0] == "npx":
        words = words[1:]
    slug = "-".join(re.sub(r"[^A-Za-z0-9_.]", "", Path(w).name) or "x" for w in words[:2]) or "cmd"
    base = f"{datetime.datetime.now():%Y%m%d-%H%M%S}-{slug}"
    p, n = d / f"{base}.log", 2
    while p.exists():
        p, n = d / f"{base}-{n}.log", n + 1
    return p


def prune(d: Path) -> None:
    logs = sorted(d.glob("*.log"), key=lambda f: (f.stat().st_mtime, f.name))
    for f in logs[:-KEEP]:
        f.unlink(missing_ok=True)


def kind(argv: list) -> str:
    w = [x for x in argv if not x.startswith("-")]
    if not w:
        return ""
    if w[0] == "mvn":
        return "mvn"
    if w[0] == "npx" and "playwright" in w[1:2]:
        return "playwright"
    return w[0] if w[0] in ("npm", "git") else ""


def blocks_mvn(lines):
    out = []
    for i, l in enumerate(lines):
        if re.search(r"<<< (FAILURE|ERROR)!", l) and not re.search(r"Tests run:", l):
            b = [l]
            j = i + 1
            if j < len(lines):
                b.append(lines[j]); j += 1
            while j < len(lines) and len(b) < 5 and re.match(r"\s+at ", lines[j]):
                b.append(lines[j]); j += 1
            cause = None  # root cause: last "Caused by:" in this stack trace
            while j < len(lines) and re.match(r"\s+(at |\.\.\. \d+ more)|Caused by:", lines[j]):
                if lines[j].startswith("Caused by:"):
                    cause = lines[j]
                j += 1
            if cause:
                b.append(cause)
            out.append(b)
        elif re.match(r"\[ERROR\] .*\.java:\[\d+,\d+\]", l):
            out.append([l])
    return out


def blocks_playwright(lines):
    """Each numbered failure: header, error, diff, the failing source line and its location."""
    out, cur = [], None
    for l in lines:
        if re.match(r"\s+\d+\) ", l):
            cur = [l]; out.append(cur); continue
        if cur is None:
            continue
        if re.match(r"\s+\d+ (failed|flaky|passed)|\s+Error Context:", l):
            cur = None; continue
        if not l.strip() or re.match(r"\s+(\d+ )?\|", l):  # blanks and code-frame lines (keep '>' line)
            continue
        if len(cur) < 14:
            cur.append(l)
    return out


def last(lines, pat):
    m = [l for l in lines if re.search(pat, l)]
    return m[-1:] if m else []


def clip(lines, width=300):
    return [l if len(l) <= width else l[:width] + " …" for l in lines]


def fit(head, blocks, tail, budget=LIMIT):
    head, tail, blocks = clip(head), clip(tail), [clip(b) for b in blocks]
    text, shown = list(head), 0
    used = sum(len(l) + 1 for l in head + tail)
    for b in blocks:
        size = sum(len(l) + 1 for l in b)
        if used + size > budget - 40:
            break
        text += b; used += size; shown += 1
    if shown < len(blocks):
        text.append(f"… {len(blocks) - shown} more failures in log")
    return text + tail


def excerpt(k: str, lines: list, rc: int) -> list:
    ok = rc == 0
    if k == "git":
        text, used = [], 0
        for l in lines:
            if used + len(l) + 1 > LIMIT - 40:
                text.append(f"… {len(lines)} lines in log")
                break
            text.append(l); used += len(l) + 1
        return text
    if k == "mvn":
        summary = last(lines, r"Tests run: \d+, Failures") + last(lines, r"BUILD (SUCCESS|FAILURE)")
        return summary if ok else fit([], blocks_mvn(lines), summary)
    if k == "playwright":
        summary = [l for l in lines if re.match(r"\s*\d+ (passed|failed|flaky|skipped)", l)]
        return summary if ok else fit([], blocks_playwright(lines), summary)
    if k == "npm":
        if ok:
            return last(lines, r"added|up to date|built|removed|changed")
        return fit([], [[l] for l in lines if re.search(r"npm ERR!|npm error|\berror\b", l, re.I)][:20], [])
    return fit([], [[l] for l in (lines[-3:] if ok else lines[-20:])], [])


def main() -> int:
    args = sys.argv[1:]
    if args[:1] == ["--"]:
        args = args[1:]
    if not args:
        print("runlog: no command", file=sys.stderr)
        return 2
    d = log_dir()
    path = log_path(d, args)
    print(f"log: {path}", flush=True)
    rc = None
    with open(path, "w", buffering=1) as f:
        f.write(f"# cmd: {shlex.join(args)}\n# cwd: {os.getcwd()}\n"
                f"# start: {datetime.datetime.now().isoformat(timespec='seconds')}\n")
        try:
            child = subprocess.Popen(args, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True,
                                     errors="replace", bufsize=1)
        except OSError as e:
            f.write(f"runlog: cannot start: {e}\n# exit: 127\n")
            print(f"runlog: cannot start {args[0]}: {e.strerror}")
            prune(d)
            return 127

        def on_signal(sig, _frame):
            child.send_signal(sig)
            try:
                child.wait(timeout=5)
            except subprocess.TimeoutExpired:
                child.kill()
            f.write(f"# exit: killed ({signal.Signals(sig).name})\n")
            f.flush()
            os._exit(128 + sig)

        signal.signal(signal.SIGTERM, on_signal)
        signal.signal(signal.SIGINT, on_signal)
        signal.signal(signal.SIGHUP, on_signal)
        for line in child.stdout:
            f.write(ANSI.sub("", line))
        rc = child.wait()
        f.write(f"# exit: {rc}\n")
    prune(d)
    lines = path.read_text(errors="replace").splitlines()[3:-1]
    for l in excerpt(kind(args), lines, rc):
        print(l)
    return rc


if __name__ == "__main__":
    sys.exit(main())
