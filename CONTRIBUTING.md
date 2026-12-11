# How work is done here

## The workflow

The project runs in one-week sprints.

1. **Backlog.** Every piece of work is a GitHub issue. Features are user
   stories ("As a player, I want ..., so that ...") with acceptance criteria,
   written with the *User story* issue form.
2. **Sprint planning.** At the start of a sprint, pick the issues it will
   finish and put them in that sprint's milestone.
3. **Work.** One issue, one branch, one pull request that says
   `Closes #12`. Tests come first (see [Testing](#testing)).
4. **Review.** Every pull request is reviewed and must pass CI before it is
   merged.
5. **Sprint review and retro.** A few lines in `docs/sprints/`: what shipped,
   what went well, what to change next time.

## Definition of Done

An issue is done when:

- its acceptance criteria are covered by tests that were written first,
  seen failing, and now pass;
- all tests pass on CI;
- the code follows the rules below;
- the lesson, README or architecture diagram is updated if the change
  affects them;
- a new or changed page fits a 375 px wide screen without sideways
  scrolling, and scores 100 for accessibility in Lighthouse;
- it was checked in the running app, restarted from the branch being
  merged, using the test database or a transaction that's rolled back,
  never by writing to the real data;
- no secrets were committed;
- the pull request is reviewed and merged.

The pull request template repeats this as a checklist.

A change to how the app looks starts with two or three options shown as
screenshots or a mock-up, and a pick, before it's built (Sprint 5 retro).

## Testing

Tests are written first: red (a failing test that says what's wanted), green
(the least code that passes it), refactor (tidy up, tests still green). The
history shows it as a `test:` commit followed by a `feat:` or `fix:` commit.

Each layer has its own kind of test and stand-in ("test double"):

| Layer | Test | Stand-in |
|---|---|---|
| Controllers | Unit, plus a web slice for the HTML | Stub or fake repository |
| Services | Unit | Fake repositories, stub Chess.com client |
| Repositories | Integration, against `chess_insights_test` | None: the SQL is what's tested |

- **Dummy:** passed in only because a signature needs it; never used.
- **Stub:** returns canned answers; no logic.
- **Fake:** really works, in a simpler way (an in-memory list instead of a
  table).
- **Mock:** checks that a call happened. Used sparingly; tests that check
  *what came out* survive refactoring better than tests that check *how*.

Run them all with `mvn test`. Database tests need `chess_insights_test`
(see `db/create-test-database.sql`).

## Branches

`main` always builds and runs. Nothing is written on it directly.

Every change starts on its own branch, named `type/short-description`, all
lowercase, words joined by hyphens:

| Prefix | For | Example |
|---|---|---|
| `feature/` | Something new a user can see or do | `feature/import-chess-com-games` |
| `fix/` | Something that was broken | `fix/home-local-time` |
| `refactor/` | Same behaviour, better code | `refactor/home-data-access` |
| `docs/` | Lessons, README, this file | `docs/contributing` |
| `test/` | Tests only | `test/opening-stats-queries` |
| `chore/` | Build, tooling, dependencies | `chore/add-flyway` |
| `perf/` | Same behaviour, faster (with timings before and after) | `perf/measure-and-index` |

When the branch is done it is merged into `main` (through a pull request
once the project is on GitHub) and deleted.

## Commits

Small and atomic: one commit does one thing, and the app builds after every
commit. If the message needs "and", it is probably two commits.

Messages follow [Conventional Commits](https://www.conventionalcommits.org):

```
type: what the commit does, in the imperative, under 72 characters

Why it was needed, when that isn't obvious from the code.
```

The types match the branch prefixes: `feat`, `fix`, `refactor`, `docs`,
`test`, `chore`, `perf`.

## Code structure

Code is grouped by feature, one package each (`home`, `games`, `openings`),
so the files that change together sit together.

Inside a feature, each class has one job:

```
Controller  ->  Service (only when there are rules)  ->  Repository interface
(web only)      (the logic: ratings, schedules)           |
                                                          JDBC implementation (the SQL)
```

- **Controllers** handle URLs, forms and templates. No SQL.
- **Services** hold the rules, added only once a feature has real logic.
- **Repositories** are interfaces. The class that implements one with SQL is
  named `Jdbc...Repository`. All SQL lives in these classes.
- Tables and indexes are created only by migration files in
  `src/main/resources/db/migration`. A migration that has run is never
  edited; a change is a new migration.
- A migration that adds a column, table or view that queries will filter on
  ends with `ANALYZE` on it. The query planner has no statistics for new
  data until then, and guesses badly (see V14 and `docs/performance.md`).

### SOLID, in this project

- **Single responsibility:** a controller doesn't run SQL; a repository
  doesn't build pages.
- **Open/closed:** a new source of games (Lichess, say) is a new class
  implementing the same interface, not an `if` inside the Chess.com one.
- **Liskov substitution:** any implementation of a repository interface can
  stand in for another, including the fakes used in tests.
- **Interface segregation:** interfaces stay small and specific to what
  their callers need.
- **Dependency inversion:** classes depend on interfaces, and Spring passes
  in the implementation through the constructor.

## Secrets

Passwords and keys go in `local.properties`, which git ignores. Never commit
one. `local.properties.example` shows what the file needs.
