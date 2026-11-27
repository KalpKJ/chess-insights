# How work is done here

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
`test`, `chore`.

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
