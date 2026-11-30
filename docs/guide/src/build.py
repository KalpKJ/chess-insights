"""Assembles the Chess Insights guide into one self-contained HTML file.

Usage, from the repository root:
    python docs/guide/src/build.py . docs/guide/chess-insights-guide.html
"""
import html
import re
import subprocess
import sys
from pathlib import Path

HERE = Path(__file__).parent
REPO = Path(sys.argv[1])
OUT = Path(sys.argv[2])

PARTS = [
    "00-head.html", "01-cover-bigpicture.html", "02-how-it-works.html", "03-files.html",
    "04-java-spring.html", "05-database.html", "06-tests.html", "07-git.html", "08-github.html",
    "09-agile.html", "10-sprints.html", "11-principles.html", "12-cheatsheet.html",
]


def git(*args):
    return subprocess.run(["git", "-C", str(REPO), *args], capture_output=True, text=True,
                          encoding="utf-8", check=True).stdout


# ---------- the Git history map ----------
COLOURS = {"feat": "#4ade80", "test": "#4ade80", "docs": "#60a5fa", "chore": "#fbbf24",
           "refactor": "#a78bfa", "fix": "#a78bfa"}
BRANCH_COLOURS = {"feature": "#4ade80", "test": "#4ade80", "docs": "#60a5fa", "chore": "#fbbf24",
                  "refactor": "#a78bfa", "fix": "#f472b6"}


def commit_colour(subject):
    m = re.match(r"(\w+):", subject)
    return COLOURS.get(m.group(1), "#c3cad6") if m else "#c3cad6"


def git_graph():
    rows = []  # (kind, hash, subject, extra)
    for line in git("log", "--first-parent", "main", "--reverse", "--format=%h %p|%s").splitlines():
        ids, subject = line.split("|", 1)
        parts = ids.split()
        h, parents = parts[0], parts[1:]
        if len(parents) == 2:
            branch_commits = git("log", "--reverse", "--format=%h|%s", f"{parents[0]}..{parents[1]}").splitlines()
            m = re.search(r"#(\d+) from KalpKJ/(\S+)", subject) or re.search(r"branch '(\S+)'", subject)
            if m and m.lastindex == 2:
                label, branch = f"PR #{m.group(1)}", m.group(2)
            else:
                label, branch = "merged locally", m.group(1) if m else "?"
            rows.append(("branch-start", None, branch, label))
            for bc in branch_commits:
                bh, bs = bc.split("|", 1)
                rows.append(("commit", bh, bs, branch))
            rows.append(("merge", h, subject, branch))
        else:
            rows.append(("main", h, subject, None))

    row_h, top = 27, 20
    main_x, br_x, text_x = 34, 104, 124
    height = top * 2 + row_h * len(rows)
    out = [f'<svg viewBox="0 0 820 {height}" role="img" aria-label="The project history as branches and merges" '
           f'style="width:100%;height:auto;font-family:var(--font)">']
    y_of = lambda i: top + i * row_h + row_h / 2
    # main line
    out.append(f'<line x1="{main_x}" y1="{top}" x2="{main_x}" y2="{height - top}" stroke="#e9edf4" stroke-width="3" opacity=".8"/>')
    i = 0
    total = 0
    while i < len(rows):
        kind, h, s, extra = rows[i]
        y = y_of(i)
        if kind == "main":
            out.append(f'<circle cx="{main_x}" cy="{y}" r="6" fill="#e9edf4"/>')
            out.append(f'<text x="{text_x}" y="{y + 4}" font-size="13.5" fill="#c3cad6"><tspan fill="#8e9aad" font-family="var(--mono)">{h}</tspan>  {html.escape(s)}</text>')
            total += 1
            i += 1
            continue
        if kind == "branch-start":
            branch, label = s, extra
            prefix = branch.split("/")[0]
            colour = BRANCH_COLOURS.get(prefix, "#c3cad6")
            j = i + 1
            while rows[j][0] == "commit":
                j += 1
            y_start, y_end = y_of(i), y_of(j)
            # branch label row
            out.append(f'<text x="{br_x + 14}" y="{y_start + 4}" font-size="13.5" font-weight="800" fill="{colour}">{html.escape(branch)}'
                       f'<tspan fill="#8e9aad" font-weight="600">  ·  {html.escape(label)}</tspan></text>')
            # loop: leave main, run down, come back
            out.append(f'<path d="M{main_x} {y_start - 8} C{main_x} {y_start + 6} {br_x} {y_start - 6} {br_x} {y_start + 10} '
                       f'L{br_x} {y_end - 10} C{br_x} {y_end + 4} {main_x} {y_end - 8} {main_x} {y_end}" '
                       f'fill="none" stroke="{colour}" stroke-width="2.5"/>')
            for k in range(i + 1, j):
                _, bh, bs, _ = rows[k]
                yy = y_of(k)
                out.append(f'<circle cx="{br_x}" cy="{yy}" r="5.5" fill="{commit_colour(bs)}" stroke="#0c0f15" stroke-width="2"/>')
                short = bs if len(bs) <= 74 else bs[:71] + "..."
                out.append(f'<text x="{text_x}" y="{yy + 4}" font-size="13.5" fill="#c3cad6"><tspan fill="#8e9aad" font-family="var(--mono)">{bh}</tspan>  {html.escape(short)}</text>')
                total += 1
            _, mh, ms, _ = rows[j]
            out.append(f'<circle cx="{main_x}" cy="{y_end}" r="7" fill="#0c0f15" stroke="{colour}" stroke-width="3"/>')
            out.append(f'<text x="{text_x}" y="{y_end + 4}" font-size="13.5" font-weight="700" fill="#e9edf4"><tspan fill="#8e9aad" font-family="var(--mono)" font-weight="400">{mh}</tspan>  {html.escape(ms)}</text>')
            total += 1
            i = j + 1
    out.append("</svg>")
    return "\n".join(out), total


# ---------- glossary ----------
def glossary():
    items = []
    for line in (HERE / "glossary.txt").read_text(encoding="utf-8").splitlines():
        if not line.strip():
            continue
        term, definition = line.split("|", 1)
        items.append((term.strip(), definition.strip()))
    items.sort(key=lambda t: t[0].lower())
    body = "\n".join(f"<div><dt>{t}</dt><dd>{d}</dd></div>" for t, d in items)
    return f"""<section class="chapter" id="glossary" data-num="13" data-title="Glossary" style="--c: var(--pink)">
  <div class="ch-head">
    <span class="icon" aria-hidden="true">📖</span>
    <div class="num">Chapter 13</div>
    <h2>Glossary</h2>
    <p>Every term in this booklet, A to Z, in one or two sentences. {len(items)} entries. In the web edition, type in the box to filter.</p>
    <label class="mark"><input type="checkbox"> I've read this chapter</label>
  </div>
  <input id="gloss-search" type="search" placeholder="Search the glossary, e.g. stub, FEN, merge" aria-label="Search the glossary">
  <dl class="gloss">
{body}
  </dl>
</section>
""", len(items)


# ---------- assemble ----------
text = "".join((HERE / p).read_text(encoding="utf-8") for p in PARTS)
graph, graph_commits = git_graph()
text = text.replace("<!--GITGRAPH-->", graph).replace("<!--COMMITS-->", str(graph_commits))
gloss, gloss_count = glossary()
text += gloss + (HERE / "99-foot.html").read_text(encoding="utf-8")

# Corrections spotted while writing.
fixes = [
    ("<p>All 45 files in the repository, what each one is for,", "<p>Every file in the repository, what each one is for,"),
    ('<span class="tree"><span class="tag2 t-java">', '<span><span class="tag2 t-java">'),
    ("(HomePageTest.java:36)", "(HomePageTest.java:35)"),
    ('data-label=".github/workflows/build.yml"', 'data-label=".github/workflows/build.yml (with explanations added after each #)"'),
    (".tree { font-family: var(--mono);", ".tree { white-space: pre; font-family: var(--mono);"),
]
for old, new in fixes:
    if old not in text:
        raise SystemExit(f"fix target not found: {old[:60]}")
    text = text.replace(old, new)

OUT.parent.mkdir(parents=True, exist_ok=True)
OUT.write_text(text, encoding="utf-8")
words = len(re.sub(r"<[^>]+>", " ", re.sub(r"<(style|script)[\s\S]*?</\1>", " ", text)).split())
print(f"wrote {OUT} ({len(text) // 1024} KB, ~{words} words, {gloss_count} glossary terms, {graph_commits} commits in the graph)")
