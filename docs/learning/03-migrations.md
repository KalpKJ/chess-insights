# Lesson 3: migrations with Flyway

So far the database has had nothing in it. Next sprint it gets tables:
players, games, positions. This lesson is about *how* those tables get
created, before deciding *what* they are.

## The problem

In your database course you probably create tables by typing
`CREATE TABLE ...` into psql or pgAdmin. That works for one database on one
computer. This project has at least three:

- `chess_insights` on your computer, the one the app uses;
- `chess_insights_test`, the one the tests use;
- the throwaway one GitHub creates for every CI run;

and later a fourth, on the server the app is hosted on.

They all need exactly the same tables. If you add a column by hand to one of
them, the others don't have it, and the app breaks somewhere else. Over
months, nobody can say for sure what any of them contains.

## The fix: migrations

A **migration** is a `.sql` file that changes the schema one step. The files
are numbered, live in the repo next to the code, and are applied in order:

```
src/main/resources/db/migration/
├── V1__create_players_and_games.sql
├── V2__create_positions_and_moves.sql
└── V3__add_opening_names.sql
```

**Flyway** is the tool that applies them. Every time the app starts:

1. It looks in the `flyway_schema_history` table to see which versions the
   database already has.
2. It runs any newer files, in order, each in its own transaction.
3. It records each one in `flyway_schema_history`.

So every database, anywhere, ends up with the same schema, built the same
way. A new developer, a new test run or a new server just starts the app.

The schema's whole history is in git too: `git log` on the migration folder
shows when each table appeared and why.

## What you saw on the first start

```
Schema history table "public"."flyway_schema_history" does not exist yet
Creating Schema History table "public"."flyway_schema_history" ...
Current version of schema "public": << Empty Schema >>
Schema "public" is up to date. No migration necessary.
```

Flyway found no history table, created one, found no migration files yet, and
had nothing more to do. Try it yourself in psql:

```sql
\c chess_insights
SELECT * FROM flyway_schema_history;
```

It's empty now. After #13 it will have a row for `V1`.

## The rules

They're in `src/main/resources/db/migration/README.md`. The important one:

**Never edit a migration that has already run.** Flyway stores a checksum of
each file it applied. If a file changes afterwards, Flyway refuses to start,
because the databases that ran the old version no longer match the file. To
change something, write a new migration: `V4__add_rating_to_players.sql`.

It feels odd at first: why not fix the typo in V1? Because V1 has already
run on every database. They can't un-run it, but they can all run V4.

## What changed in the code

Two dependencies in `pom.xml`:

```xml
<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-starter-flyway</artifactId>
</dependency>
<dependency>
  <groupId>org.flywaydb</groupId>
  <artifactId>flyway-database-postgresql</artifactId>
</dependency>
```

That's all the setup. Spring Boot notices Flyway is present and runs it at
start-up against whichever database the app connects to: the real one when
you run the app, the test one when you run the tests. There's no
configuration file, because the defaults (files in `db/migration`, run at
start-up) are what we want. That's KISS: no setting exists until it's needed.

## The test, and how it was built test-first

`DatabaseMigrationsTest` has two tests:

```java
@Autowired
private Flyway flyway;

@Test
void appliesEveryMigrationAtStartUp() {
    assertThat(flyway.info().pending()).isEmpty();
}

@Test
void recordsWhatItAppliedInTheHistoryTable() {
    Boolean historyExists = jdbc.queryForObject(
            "SELECT to_regclass('flyway_schema_history') IS NOT NULL", Boolean.class);
    assertThat(historyExists).isTrue();
}
```

It was built in three commits, which is what TDD looks like in the history:

1. **Red** (`test: expect Flyway to build the database at start-up`). The
   test only checked for the history table. It failed: "Expecting value to be
   true but was false".
2. **Green** (`chore: add Flyway ...`). Added the two dependencies. The test
   passed.
3. **Refactor** (`refactor: tie the migration tests to Flyway itself`).
   A flaw showed up: the history table *stays* in the test database once
   created. If someone removed Flyway later, the old table would still be
   there and the test would still pass. It would be testing leftovers, not
   the app. So the test now asks Spring for the `Flyway` object itself. Without
   the library, the file doesn't compile; with Flyway switched off, Spring has
   nothing to inject. Either way, the test fails, as it should. To be sure,
   Flyway was taken out of `pom.xml` for a moment, and the test did fail.

The lesson in that refactor: **a test that passes for the wrong reason is
worse than no test**, because it makes you feel safe. Always ask "what would
make this fail?"

`to_regclass('name')` is a PostgreSQL function that returns the table if it
exists and `NULL` if it doesn't, which makes "does this table exist?" a
one-line query.
