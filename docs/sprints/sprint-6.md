# Sprint 6: Ship

**Dates:** 11 – 18 December 2026
**Goal:** put Chess Insights on the internet, public, and on the portfolio.

## Planning

### What's in, in order

| Order | Issue | What | Why here |
|---|---|---|---|
| 1 | #32, part 1 | Only the owner changes data online: sign in to import and to save drill answers; visitors browse and try drills without saving | A public site must not let anyone import, fill the database or break the streak |
| 2 | #32, part 2 | A Docker image with Stockfish, production settings, `/ping`, `render.yaml`, and the steps to copy the database to Neon | What the host needs |
| 3 | #32, part 3 | Deploy: Kalp creates the service, copies the data, and the keep-awake visit starts | Needs parts 1 and 2 merged |
| 4 | #33 | The README, then the repository goes public | Needs the live address for the README |
| 5 | #34 | The portfolio and the résumé | Needs the live address and the public repo |

### Decisions made at planning

- **Hosting: Render (app) + Neon (database) + a keep-awake visit** (Kalp's
  choice, path 2).
  - **Render's free web service** runs the Docker image, in Ohio. It sleeps
    after 15 minutes without a visit, and waking takes about a minute.
  - **Neon's free Postgres**, in AWS US East 2 (Ohio), next to the app:
    0.5 GB (the database is 113 MB), 100 compute hours a month, and it
    sleeps when idle.
  - **The keep-awake visit:** a cron job on a friend's Hostinger Business
    Web Hosting asks `/ping` every 10 minutes, so the app never sleeps.
    cron-job.org is the backup.
  - **`/ping` never touches the database,** so Neon can still sleep and stay
    within its 100 hours.
  - An always-awake app uses up to 744 of Render's 750 free hours a month,
    so it's the only free service on that account.
  - **Rejected:**
    - Hostinger itself: Business Web Hosting can't run Java (that needs a
      VPS) and has no PostgreSQL.
    - Fly.io: no free tier any more.
    - Render's own free Postgres: it expires after 30 days.
    - Oracle's free VM: a whole server to keep patched.
- **Only the owner changes data online** (Claude's recommendation, accepted
  by Kalp). One account, whose password is kept only as a hash in Render's
  settings. Visitors see every page and can answer drills, but their
  answers aren't saved, and they can't import. With no owner password set
  (the laptop, the tests), nothing changes from today.
- **Stockfish runs on the server.** Ubuntu's package goes into the image, so
  new games get reviewed and new leaks analysed online.
- **The data moves with `pg_dump` and `pg_restore`, run by Kalp,** so the
  database password never passes through Claude. It's restored into the
  empty Neon database before the first deploy, so Flyway finds every
  migration already applied.
- **Secrets live in Render's settings, never in Git:** the database
  address, user and password, and the owner's password hash.

### Hidden scope, checked

- A sign-in needs Spring Security, and with it CSRF tokens on every form
  that posts. The drill board's final click and `drill.js` need a token
  too, so the drill's answer becomes a form of its own.
- Render gives the app 512 MB. The JVM must be told to fit, alongside
  Stockfish.
- There's no Docker on the laptop, so CI builds the image to prove the
  `Dockerfile` works.
- The README needs screenshots of the live site, so it comes after the
  deploy.

### Working agreements (from the Sprint 5 retro)

- Agree a look from two or three options before building it.
- Check in the running app, restarted from the branch, before saying it's
  done. Never check by writing to the real data.
- One pull request per job, under about 1,000 lines, vendored files
  counted apart.

### Not in this sprint

- #11, Kalp's exercise: still in the backlog.
- A custom domain: an `onrender.com` address is enough for now.

## Review

(At the end of the sprint.)

## Retro

(At the end of the sprint.)
