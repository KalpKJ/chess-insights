# Chess Insights

**Learn from your own Chess.com games.** Chess Insights imports every game
a player has played and shows where they win and lose: by colour, time
control and opening, through an opening tree, and as **leaks**, the
positions they reach often and score badly from. Stockfish judges every
move, and each leak worth fixing becomes a **drill card** that comes back on
a schedule until the better move sticks.

**Live:** <https://chess-insights-9kgr.onrender.com>

![A game replayed: each move judged by Stockfish, with a ?? badge on the board for a blunder](docs/screenshots/replay.png)

## What it does

- **Import:** type a Chess.com username; every game is copied in, with each
  position and move stored once, so transpositions meet. Progress shows
  while it runs.
- **Insights:** results by colour and time control, rating over time,
  results by opening, an opening tree you click through, and the games
  behind any position. All of them filter by time control, colour and
  dates.
- **Leaks:** positions where you score below your usual with that colour,
  most costly first. The usual move in each is checked by Stockfish, and
  those it says lose more than 0.3 pawns become drills.
- **Game review:** open a game and Stockfish judges every move (best,
  inaccuracy, mistake, blunder) from the winning chances it gave away, the
  way Lichess does. Step through it on a board, with the arrow keys or the
  scoresheet.
- **Drills:** find the better move on a board you can drag or click. Cards
  come back on Leitner boxes (1, 2, 4, 8, 16, 32 days), up to 10 new a day,
  with a practice streak.
- **Works for everyone:** every page scores 100 for accessibility in
  Lighthouse, works with a keyboard and a screen reader, fits a 375 px
  phone, follows the system's light or dark theme, and works without
  JavaScript (scripts only make it smoother).

| Dashboard | A drill card |
|---|---|
| ![The dashboard: results by colour, rating trends, cards due and the top leaks](docs/screenshots/dashboard.png) | ![A drill card answered: your move, Stockfish's best, and your usual move with its score](docs/screenshots/drill.png) |

| Leaks | Opening tree |
|---|---|
| ![The leaks: positions reached often and scored badly from, most costly first](docs/screenshots/leaks.png) | ![The opening tree: the moves played from a position, with results](docs/screenshots/tree.png) |

## How it's built

| | |
|---|---|
| App | Java 21, Spring Boot 4.2, server-rendered pages with Thymeleaf |
| Database | PostgreSQL 17, hand-written SQL through `JdbcTemplate`, migrations with Flyway (21 so far) |
| Chess | [chesslib](https://github.com/bhlangonijr/chesslib) for the rules; [Stockfish](https://stockfishchess.org) run as a separate program, spoken to over UCI |
| Pages | htmx for small live updates; [gchessboard](https://github.com/mganjoo/gchessboard) for the draggable board; no front-end framework |
| Tests | 585 tests: unit, page slices, and every SQL query against a real test database |
| Hosting | Render (the Docker image), Neon (PostgreSQL), a cron job keeping it awake: see [docs/deploy.md](docs/deploy.md) |

- **Architecture:** diagrams of the parts and how they talk, in
  [docs/architecture.md](docs/architecture.md).
- **Database:** every table, and why each is shaped as it is, in
  [docs/database.md](docs/database.md).
- **Speed:** every query is timed on the real data and kept under 100 ms,
  with each measurement and the fixes it led to in
  [docs/performance.md](docs/performance.md).

## Run it on your computer

You need **Java 21**, **Maven 3.9** and **PostgreSQL 17**. Stockfish is
optional: without it, everything works except the engine's judgements.

1. **Get the code:**
   ```
   git clone https://github.com/KalpKJ/chess-insights.git
   cd chess-insights
   ```
2. **Create the database.** Copy `db/local-setup.sql.example` to
   `db/local-setup.sql`, choose a password in it, then run it as the
   `postgres` superuser:
   ```
   psql -U postgres -f db/local-setup.sql
   psql -U postgres -f db/create-test-database.sql
   ```
   The second line makes the separate database the tests use.
3. **Tell the app the password.** Copy `local.properties.example` to
   `local.properties`, and put the same password after
   `spring.datasource.password=`. Git ignores this file.
4. **Optionally, Stockfish:** download it from
   [stockfishchess.org](https://stockfishchess.org/download/) and add its
   path to `local.properties`, for example:
   ```
   stockfish.path=C:/tools/stockfish/stockfish-windows-x86-64.exe
   ```
5. **Start it:**
   ```
   mvn spring-boot:run
   ```
   Flyway creates every table on the first start. Open
   <http://localhost:8080>, click **Import games**, and type a Chess.com
   username.

To run the tests: `mvn verify`.

## How it was made

Seven short sprints (0 to 6), run like a small team:

- **Stories:** user stories as GitHub issues, with acceptance criteria and
  a project board.
- **Test first:** a failing test before every change.
- **Small pull requests:** checked by CI before merging.
- **A review and retro after each sprint:** in [docs/sprints](docs/sprints).

How the work is done is in [CONTRIBUTING.md](CONTRIBUTING.md). Each step
is explained, for learning, in [docs/learning](docs/learning) (36 lessons),
and [docs/guide](docs/guide) is an illustrated guide to the whole project.

## Credits

Chess Insights uses other people's work: chesslib, the Lichess opening
names, htmx, gchessboard, the Cburnett pieces and Stockfish. Their
licences are in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
Chess.com's public API supplies the games.

## Licence

The code is under the [MIT licence](LICENSE). The works of others listed in
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) keep their own licences:
the Cburnett pieces are CC BY-SA 3.0, and Stockfish, installed into the
Docker image but not part of this repository, is GPL-3.0.
