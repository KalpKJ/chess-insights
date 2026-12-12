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

## Review: what shipped

Finished on 12 December, six days before the due date.

| Issue | What | Pull request |
|---|---|---|
| #32 | Online, only the signed-in owner changes data (Spring Security, a BCrypt hash in the host's settings, CSRF tokens on every posting form) | #95 |
| #32 | A Docker image with Stockfish, production settings, `/ping`, `render.yaml`, CI that starts the image, and `docs/deploy.md` | #96 |
| #32 | Live on Render with Neon, the data copied, a Hostinger cron job keeping it awake; a favicon, linked from every page | #97, #99 |
| #33 | The README with screenshots of the live site, the MIT licence, and the repository made public | #98 |
| #34 | On the portfolio (second in the main projects, and in place of Ask the Gita) and first on the résumé | KalpKJ.github.io #1, #2 |

Also: the sprint 6 plan (#94) and lesson 36.

**The sprint goal was met.** Chess Insights is live at
<https://chess-insights-9kgr.onrender.com>, public at
<https://github.com/KalpKJ/chess-insights>, and on the portfolio.

- **Free:** Render, Neon and a friend's cron job.
- **Always awake:** after 21 minutes with no other visits, `/ping`
  answered in 0.4 s.
- **Live checks:** every page loads in 0.2–1.3 s once warm, Lighthouse
  accessibility is 100, nothing scrolls sideways at 375 px, and visitors
  can't import or save answers.
- **A fresh clone,** set up from the README, passed every test and ran.

### Found by looking, not in the plan

- **Two restores, and one check too early.** `pg_restore` ran twice: the
  second run's "already exists" errors were harmless. A check run before
  the restore finished said `games` didn't exist. Counting the tables in
  each schema settled it.
- **No favicon.** Browsers ask for `/favicon.ico` by themselves, so every
  live page logged a 404. Adding the file wasn't enough, because a browser
  that had seen the 404 kept showing no icon, so every page now links it.
- **One failed deploy** (#98, docs only), on Render's side. The site kept
  serving the previous version, and the next deploy succeeded.
- **`git stash` doesn't hide new files,** so a "red" run of the favicon
  test passed. Moving the file away proved it red.

### Numbers at the end of the project

| | Sprint 0 | Sprint 1 | Sprint 2 | Sprint 3 | Sprint 4 | Sprint 5 | Sprint 6 |
|---|---|---|---|---|---|---|---|
| Tests | 5 | 69 | 146 | 295 | 399 | 569 | 586 |
| Migrations | 0 | 9 | 9 | 15 | 16 | 21 | 21 |
| Largest pull request (lines added) | | 8,269 (mostly data) | 838 | 1,872 | 1,087 | 3,891 | 665 |
| CI runs, all green | 6 | 12 more (18) | 14 more (32) | 18 more (50) | 27 more (77) | 27 more (104) | 15 more (119) |

**Not done:** #11, Kalp's Lesson 1 exercise, is closed as not planned.

## Retro

**Went well**

- **Small pull requests again.** Every one was under 700 lines (a Sprint 5
  action).
- **No secrets passed through the chat.** Kalp ran every command that
  needed a password, and Render holds only the owner's password hash.
- **Checked in the running app, without real data** (a Sprint 5 action).
  The owner rules were checked as a visitor on a local jar, and the image
  on CI against an empty database.
- **The Dockerfile was proven before the first deploy,** by a CI job,
  since the laptop has no Docker.
- **Choices were made from options.** The host (three paths, then the
  Hostinger question) and the licence were Kalp's picks.

**To improve**

- **Instructions with placeholders invite pasting them as they are.**
  `PASTE-NEON-LINE-HERE` ended up in a command. Next time, give an empty
  `""` and say where to paste.
- **The favicon took two pull requests.** A file, then the link; checking
  how browsers ask for it would have made it one.

**After the project**

- Keep `main` deployable: every merge goes live.
- If the cron job stops, the site only sleeps; cron-job.org is the backup.
