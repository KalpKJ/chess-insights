# Architecture

Diagrams are written in Mermaid, so GitHub draws them and they change in the
same pull request as the code they describe. They follow the C4 model:
start wide (who uses the system), then zoom in (what runs where, then what's
inside the app).

Solid lines are built. Dashed lines are planned.

## 1. Context: who and what the system talks to

```mermaid
flowchart LR
    player(["Chess player<br/><i>wants to know where they go wrong</i>"])
    app["<b>Chess Insights</b><br/>imports the player's games,<br/>finds patterns, drills mistakes"]
    chesscom["<b>Chess.com</b><br/>public game archives<br/><i>external</i>"]
    stockfish["<b>Stockfish</b><br/>chess engine, installed separately<br/><i>external program</i>"]

    player -- "uses, in a browser" --> app
    app -- "downloads games<br/>(HTTPS, JSON)" --> chesscom
    app -- "asks for the best moves<br/>(UCI, text over pipes)" --> stockfish
```

## 2. Containers: what runs where

```mermaid
flowchart LR
    browser["<b>Browser</b><br/>HTML and CSS,<br/>htmx"]
    subgraph server ["Server"]
        app["<b>Web app</b><br/>Java 21, Spring Boot 4<br/>pages, import, insights"]
        db[("<b>PostgreSQL 17</b><br/>games, positions,<br/>openings, analyses, drills")]
        stockfish["<b>Stockfish</b><br/>a separate process,<br/>started by the app"]
    end
    chesscom["<b>Chess.com API</b><br/><i>external</i>"]

    browser -- "HTTP: pages and forms" --> app
    app -- "SQL over JDBC" --> db
    app -- "HTTPS: monthly archives" --> chesscom
    app -- "UCI over standard input and output" --> stockfish
```

Two containers we own: the app and its database. The browser gets finished
HTML from the server; there is no separate JavaScript frontend (KISS).

## 3. Components: inside the web app

Code is grouped by feature. Every feature has the same layers, and calls
only go one way: down.

```mermaid
flowchart TB
    subgraph web ["Web layer: URLs, forms, templates"]
        homeC["HomeController"]
        importC["ImportController"]
        playerC["DashboardController<br/>(the player page)"]
        gamesC["GamesController"]
        resultsC["ResultsController"]
        ratingsC["RatingsController<br/>+ RatingChart"]
        openingsC["OpeningsController<br/>+ OpeningTable"]
        treeC["OpeningTreeController"]
        leaksC["LeaksController"]
        gameC["GameController<br/>+ BoardView"]
        notImported["PlayerNotImportedHandler<br/>(one 404 for every player page)"]
        drillsC["DrillsController<br/>+ DrillBoard, Answer"]
    end

    subgraph logic ["Service layer: rules, only where there are rules"]
        importJobs["ImportJobs<br/>(runs imports in the background, keeps their progress)"]
        importS["GameImportService"]
        analyser["LeakAnalyser<br/>(analyses leaks in the background)"]
        reviewer["GameReviewer<br/>(reviews a game when it's opened)"]
        cardMaker["CardMaker<br/>(a card for each leak whose usual move is a mistake)"]
        drillS["DrillScheduler<br/>(Leitner boxes)"]
    end

    subgraph data ["Repository layer: interfaces, with JDBC implementations holding the SQL"]
        homeR["DatabaseInfoRepository"]
        gamesR["GameRepository<br/>JdbcGameRepository"]
        totalsR["GameTotalsRepository<br/>JdbcGameTotalsRepository"]
        playersR["ImportedPlayerRepository<br/>JdbcImportedPlayerRepository"]
        resultsR["ResultsRepository<br/>JdbcResultsRepository"]
        ratingsR["RatingsRepository<br/>JdbcRatingsRepository"]
        openingsR["OpeningResultsRepository<br/>JdbcOpeningResultsRepository"]
        treeR["OpeningTreeRepository<br/>JdbcOpeningTreeRepository"]
        leaksR["LeaksRepository, LeakPositions<br/>JdbcLeaksRepository"]
        analysisR["AnalysisRepository<br/>JdbcAnalysisRepository"]
        gamesListR["GamesRepository<br/>JdbcGamesRepository"]
        replayR["GameReplayRepository<br/>JdbcGameReplayRepository"]
        refresher["PositionResultsRefresher"]
        drillR["CardRepository<br/>JdbcCardRepository"]
        drillPagesR["DrillRepository<br/>JdbcDrillRepository"]
        reviewsR["GameReviews<br/>JdbcGameReviews"]
        scheduleR["ScheduleRepository<br/>JdbcScheduleRepository"]
    end

    client["ChessComClient<br/>(interface)<br/>HttpChessComClient"]
    pgn["PgnReader<br/>(interface)<br/>ChesslibPgnReader"]
    engine["Engine<br/>(interface)<br/>UciEngine"]
    stockfish["Stockfish"]
    chesslib["chesslib<br/>(library: the rules of chess)"]
    db[("PostgreSQL")]
    chesscom["Chess.com API"]

    homeC --> homeR
    homeC --> totalsR
    homeC --> playersR
    playerC --> playersR
    playerC --> resultsR
    playerC --> ratingsR
    playerC --> leaksR
    importC --> importJobs
    importJobs -- "GameImporter, on a background thread" --> importS
    importS --> client
    importS --> pgn
    importS --> gamesR
    importS --> playersR
    resultsC --> playersR
    resultsC --> resultsR
    ratingsC --> playersR
    ratingsC --> ratingsR
    openingsC --> playersR
    openingsC --> openingsR
    treeC --> playersR
    treeC --> treeR
    leaksC --> playersR
    leaksC --> leaksR
    gamesC --> playersR
    gamesC --> treeR
    gamesC --> gamesListR
    gameC --> playersR
    gameC --> replayR
    importS -- "GamesImported (event)" --> refresher
    refresher -- "PositionResultsRefreshed (event)" --> analyser
    analyser --> leaksR
    analyser --> analysisR
    analyser --> engine
    engine --> stockfish
    analyser -- "LeaksAnalysed (event)" --> cardMaker
    gameC -- "GameOpened (event)" --> reviewer
    reviewer --> reviewsR
    reviewer --> engine
    cardMaker --> leaksR
    cardMaker --> drillR
    drillsC --> playersR
    drillsC --> drillPagesR
    drillsC --> analysisR
    drillsC --> drillS
    drillS --> scheduleR
    playerC -- "DueDrills" --> drillS

    homeR --> db
    gamesR --> db
    totalsR --> db
    playersR --> db
    resultsR --> db
    ratingsR --> db
    openingsR --> db
    treeR --> db
    leaksR --> db
    gamesListR --> db
    replayR --> db
    refresher --> db
    analysisR --> db
    drillR --> db
    drillPagesR --> db
    reviewsR --> db
    scheduleR --> db
    client --> chesscom
    pgn --> chesslib

    classDef planned stroke-dasharray: 5 5
```

The rules that keep it this way:

- **Down only.** A controller calls a service or a repository; a repository
  never calls a controller. No layer skips upward.
- **Least knowledge.** A controller talks to the object directly below it.
  It never reaches through it (`service.repository().jdbc()`).
- **Interfaces at the edges.** Anything that leaves the app (the database,
  Chess.com) sits behind an interface, so tests can swap in a stub or fake.
- **Services only where there are rules.** The home page has no rules, so its
  controller talks straight to its repository. Importing games has rules
  (skip duplicates, keep going after a bad game), so it gets a service.

## 4. A request, step by step: the home page today

```mermaid
sequenceDiagram
    actor P as Player
    participant B as Browser
    participant C as HomeController
    participant R as JdbcDatabaseInfoRepository
    participant D as PostgreSQL

    P->>B: opens localhost:8080
    B->>C: GET /
    C->>R: fetch()
    R->>D: SELECT current_database(), version(), localtimestamp
    D-->>R: one row
    R-->>C: DatabaseInfo
    C-->>B: home.html, filled in
    B-->>P: the page
```

Every page in the app will follow this same path.

## 5. How each layer is tested

| Layer | Test kind | Stand-ins | Database |
|---|---|---|---|
| Controllers | Unit test, plus a web slice test for the HTML | Stub or fake repositories and services | None |
| Services | Unit tests | Fakes for repositories, a stub for the Chess.com client | None |
| The Chess.com client | Slice test (`@RestClientTest`) | A pretend Chess.com (`MockRestServiceServer`) answering with sample JSON; a spy instead of real waiting | None |
| Repositories (the SQL) | Integration tests | None: the SQL is what's being tested | `chess_insights_test` |
| The whole app | A smoke test (it starts), and one test through the real web server (session ids stay out of addresses) | None | `chess_insights_test` |

Most tests are fast unit tests. Fewer tests are slow ones that need a
database. That's the test pyramid.
