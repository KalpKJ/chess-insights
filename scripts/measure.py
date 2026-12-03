"""Time a SQL query the same way every time: EXPLAIN ANALYZE, several runs, median.

Usage, from the project folder:

    python scripts/measure.py scripts/queries/games-reaching-a-position.sql
    python scripts/measure.py scripts/queries/*.sql --runs 9 --database chess_insights_test

Each run asks PostgreSQL to execute the query and report how long it took
(EXPLAIN ANALYZE). The first run reads data from disk into memory, so it's
thrown away as a warm-up; the median of the rest is reported, because one
slow run (Windows doing something else) shouldn't decide the answer.

It also prints how PostgreSQL found the rows: "Index Scan" means it used an
index; "Seq Scan" means it read the whole table.

Reads the database password from local.properties, like the app does.
Needs psql, which comes with PostgreSQL.
"""

import argparse
import json
import re
import statistics
import subprocess
import sys
from pathlib import Path

PSQL = r"C:\Program Files\PostgreSQL\17\bin\psql.exe"


def password() -> str:
    for line in Path("local.properties").read_text(encoding="utf-8").splitlines():
        if line.startswith("spring.datasource.password="):
            return line.split("=", 1)[1].strip()
    sys.exit("No spring.datasource.password in local.properties")


def explain(sql: str, database: str, secret: str) -> dict:
    """Runs the query once under EXPLAIN ANALYZE and returns PostgreSQL's plan as JSON."""
    result = subprocess.run(
        [PSQL, "-h", "localhost", "-U", "chess_insights", "-d", database, "-X", "-q", "-t", "-A",
         "-c", f"EXPLAIN (ANALYZE, FORMAT JSON) {sql}"],
        capture_output=True, text=True, encoding="utf-8",
        env={"PGPASSWORD": secret, "SYSTEMROOT": r"C:\Windows"},
    )
    if result.returncode != 0:
        sys.exit(result.stderr.strip())
    return json.loads(result.stdout)[0]


def scans(node: dict, found: list) -> list:
    """Every way the plan reads a table, e.g. 'Index Scan on moves using one_row_per_move'."""
    if "Relation Name" in node:
        how = f"{node['Node Type']} on {node['Relation Name']}"
        if "Index Name" in node:
            how += f" using {node['Index Name']}"
        found.append(how)
    for child in node.get("Plans", []):
        scans(child, found)
    return found


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("files", nargs="+", type=Path)
    parser.add_argument("--runs", type=int, default=7)
    parser.add_argument("--database", default="chess_insights")
    args = parser.parse_args()
    secret = password()

    for file in args.files:
        # Drop comment lines and the final semicolon: EXPLAIN wraps the query.
        sql = re.sub(r"--[^\n]*", "", file.read_text(encoding="utf-8")).strip().rstrip(";")
        explain(sql, args.database, secret)  # warm-up, not counted
        plans = [explain(sql, args.database, secret) for _ in range(args.runs)]
        times = sorted(p["Execution Time"] for p in plans)
        print(f"{file.name}: median {statistics.median(times):.2f} ms "
              f"(fastest {times[0]:.2f}, slowest {times[-1]:.2f}, {args.runs} runs, {args.database})")
        for how in dict.fromkeys(scans(plans[0]["Plan"], [])):
            print(f"    {how}")


if __name__ == "__main__":
    main()
