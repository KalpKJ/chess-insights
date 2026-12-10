# Third-party notices

Chess Insights uses these works by others, under these licences.

## chesslib

Java chess library: legal moves, FEN, SAN and UCI.

- Source: <https://github.com/bhlangonijr/chesslib>, version 1.3.7, via JitPack
- Licence: [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0)
- Copyright: the chesslib authors (GitHub: bhlangonijr and contributors)

## Lichess chess opening names

The 3,865 named openings in `data/openings/lichess-openings.tsv`.

- Source: <https://github.com/lichess-org/chess-openings>
- Licence: public domain; any curation released under [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/)
- Details: `data/openings/README.md`

## htmx

A small JavaScript library that lets HTML ask the server for part of a page
(`hx-get`, `hx-trigger`). Kept in the repository, served by the app itself
from `/js/htmx.min.js`, so no page contacts another site.

- Source: <https://htmx.org>, version 2.0.11, from the npm registry
  (`htmx.org-2.0.11.tgz`, its published sha512 checked on download)
- File: `src/main/resources/static/js/htmx.min.js`, unchanged,
  SHA-256 `d6fdc75f204e6bdefa99b69bf1e6d4ac69b8a364f77929f45c13476b4000f717`
- Licence: [Zero-Clause BSD](https://opensource.org/license/0bsd) (0BSD): use, copy and change it for
  any purpose, no notice required. Recorded here anyway.

## Spring Boot, PostgreSQL JDBC driver, Flyway and other build libraries

Downloaded by Maven from Maven Central under their own licences (mostly
Apache 2.0, the PostgreSQL driver under the BSD-2-Clause licence). See each
library's entry in `pom.xml`.

## Cburnett chess pieces

The pieces drawn on every board: gchessboard's own set, also saved as files
for the server-drawn board.

- Source: [User:Cburnett](https://commons.wikimedia.org/wiki/User:Cburnett) on
  Wikimedia Commons, as adapted (SVGO) and bundled in gchessboard 1.4.0
- Licence: [CC BY-SA 3.0](https://creativecommons.org/licenses/by-sa/3.0/)
- Files: `src/main/resources/static/pieces/cburnett/`, unchanged from the bundle;
  checksums in that folder's `README.md`. The bundle itself carries them too.

## gchessboard

The chess board on the drill and replay pages, when JavaScript runs.

- Source: <https://github.com/mganjoo/gchessboard>, version 1.4.0, from the npm registry
- Licence: [MIT](https://github.com/mganjoo/gchessboard/blob/main/LICENSE)
- Copyright: Milind Ganjoo
- Files: `src/main/resources/static/js/vendor/gchessboard-1.4.0/`, unchanged; checksums in
  its `README.md`

## Stockfish (used, not included)

The chess engine that finds the better move for each leak (#80). It is **not**
in this repository and isn't shipped with the app: it's a separate program,
installed on its own, that the app starts and exchanges lines of text with
(the UCI protocol), so none of its code is part of Chess Insights.

- Source: <https://stockfishchess.org>, <https://github.com/official-stockfish/Stockfish>
- Licence: [GNU General Public License v3](https://www.gnu.org/licenses/gpl-3.0.html)
- Locally: Stockfish 19, `stockfish-windows-x86-64-universal.zip` from the
  official release, SHA-256 checked on download; its path goes in
  `local.properties` as `stockfish.path`
- On CI: Ubuntu's `stockfish` package
