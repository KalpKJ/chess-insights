# Opening names

`lichess-openings.tsv` is the chess opening list published by Lichess:
<https://github.com/lichess-org/chess-openings>.

| | |
|---|---|
| Source | the `chess-openings` build (`dist/all.tsv`) from the repository's own CI, run 44830136684 on `master`, 20 November 2026 |
| Rows | 3,865 openings |
| Columns | `eco`, `name`, `pgn`, `uci`, `epd` (tab-separated, UTF-8) |
| SHA-256 | `0e2d65bf25ff37fcd4f7053c138dd60782bea4c1aaa91b801549f304aaed92e1` |
| Licence | Public domain. In its words: "As a collection of facts, this data set is in the public domain." Insofar as the curation qualifies for copyright, it is released under the [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) Public Domain Dedication. |

Thanks to the Lichess contributors who curate it.

## How it gets into the database

`epd` is the opening's position as FEN without move counters, with an en
passant square only when a capture there is possible: the same format as
`positions.fen`. That's what lets a position be matched to its name.

The migration `V9__load_openings.sql` is generated from this file. Don't
edit it by hand; to load a newer list, replace this file and generate a new
migration (a migration that has run is never edited):

```
python scripts/generate_openings_migration.py data/openings/lichess-openings.tsv src/main/resources/db/migration/V9__load_openings.sql
```
