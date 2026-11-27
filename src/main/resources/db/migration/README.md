# Migrations

Flyway builds the database from the `.sql` files in this folder, in version
order, when the app starts. Each file runs once; Flyway records it in the
`flyway_schema_history` table and skips it from then on.

## Naming

```
V<number>__<what_it_does>.sql
```

Two underscores after the number. For example:

```
V1__create_players_and_games.sql
V2__create_positions_and_moves.sql
```

## Rules

- **Never edit a migration that has run.** Flyway stores a checksum of every
  file it applied and refuses to start if one changes. To change the schema,
  add a new migration.
- **One change per migration**, so each file is easy to review.
- Every migration runs against the test database too, so the tests always
  see the same schema as the app.
