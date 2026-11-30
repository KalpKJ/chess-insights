"""Turns the Lichess opening list into a Flyway migration that loads it.

Usage, from the repository root:
    python scripts/generate_openings_migration.py <openings.tsv> <migration.sql>

The TSV has the columns eco, name, pgn, uci, epd. Each row becomes one row
of the openings table; epd is stored as fen.
"""
import csv
import sys

BATCH = 500  # rows per INSERT statement


def sql_text(value: str) -> str:
    """A SQL string literal: wrapped in single quotes, with ' doubled."""
    return "'" + value.replace("'", "''") + "'"


def main(source: str, target: str) -> None:
    with open(source, encoding="utf-8", newline="") as f:
        rows = list(csv.DictReader(f, delimiter="\t"))

    lines = [
        "-- Loads the Lichess opening list into openings.",
        f"-- GENERATED from {source.replace(chr(92), '/')} by scripts/generate_openings_migration.py.",
        "-- Don't edit by hand; see data/openings/README.md.",
        f"-- {len(rows)} openings.",
        "",
    ]
    for start in range(0, len(rows), BATCH):
        batch = rows[start:start + BATCH]
        lines.append("INSERT INTO openings (eco, name, pgn, fen) VALUES")
        values = [
            f"    ({sql_text(r['eco'])}, {sql_text(r['name'])}, {sql_text(r['pgn'])}, {sql_text(r['epd'])})"
            for r in batch
        ]
        lines.append(",\n".join(values) + ";")
        lines.append("")

    with open(target, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(lines))
    print(f"wrote {target}: {len(rows)} openings in {-(-len(rows) // BATCH)} INSERT statements")


if __name__ == "__main__":
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    main(sys.argv[1], sys.argv[2])
