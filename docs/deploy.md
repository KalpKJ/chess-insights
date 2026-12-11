# Putting Chess Insights online (#32)

The app runs on **Render** (free), the database on **Neon** (free), and a
**cron job** visits `/ping` every 10 minutes so Render never puts the app
to sleep. The reasons are in `docs/sprints/sprint-6.md`.

```
 visitors ──HTTPS──▶ Render: the Docker image (app + Stockfish) ──▶ Neon: PostgreSQL 17
                          ▲
 Hostinger cron ──/ping───┘ every 10 minutes (never touches the database)
```

Do these once, in order. Commands are for PowerShell on the laptop, run
from `C:\dev\chess-insights`.

**Never paste a password or a connection string into a chat, an issue or a
file in this repository.** They go only into Render's settings, or into a
command you run yourself.

## 1. Neon: the database

1. In the Neon project, open **Connect**. Pick the branch, the database
   `neondb` and the role `neondb_owner`, and turn **Connection pooling
   off** (the direct address).
2. Copy the connection string into a private note:
   `postgresql://neondb_owner:PASSWORD@HOST/neondb?sslmode=require`.
   You need three parts of it:
   - **HOST:** the part after `@` and before `/`, like
     `ep-royal-lab-….us-east-2.aws.neon.tech`;
   - **PASSWORD:** between `neondb_owner:` and `@`;
   - **USER:** `neondb_owner`.

## 2. Copy your data to Neon

On the laptop, dump the local database to one file. It isn't committed:
`*.dump` is ignored by Git.

```powershell
& "C:\Program Files\PostgreSQL\17\bin\pg_dump.exe" --format=custom --no-owner --no-privileges --host=localhost --username=chess_insights --file=chess-insights.dump chess_insights
```

It asks for the local database password (the one in `local.properties`).

Then restore the file into Neon. Paste your own connection string between
the quotes; the command runs only on your computer:

```powershell
& "C:\Program Files\PostgreSQL\17\bin\pg_restore.exe" --no-owner --no-privileges --dbname="postgresql://neondb_owner:PASSWORD@HOST/neondb?sslmode=require" chess-insights.dump
```

This copies everything: your games, analyses, cards, answers, and
`flyway_schema_history`. When the app first starts on Render, Flyway finds
every migration already applied and changes nothing. Restore **before** the
first deploy, into an empty database.

Delete `chess-insights.dump` afterwards if you like; your laptop's database
still has everything.

## 3. Your owner password, as a hash

Online, only you can import and have drill answers saved, once signed in
(lesson 36). Render keeps only a **hash** of your password. To make it:

```powershell
$crypto = (Get-ChildItem "$env:USERPROFILE\.m2\repository\org\springframework\security\spring-security-crypto" -Recurse -Filter *.jar | Select-Object -First 1).FullName
java -cp $crypto scripts\HashPassword.java
```

Type a new password (at least 12 characters, not one you use anywhere
else). It isn't shown as you type. Copy the line it prints, starting
`$2a$12$`, into your private note. Keep the password itself in your
password manager: it's what you'll type on the sign-in page.

## 4. Render: the app

1. On render.com: **New**, then **Blueprint**, then pick `KalpKJ/chess-insights`.
   Render reads `render.yaml`: one free web service, in Ohio, built from
   the `Dockerfile`, deployed from `main`.
2. Render asks for four values. Fill them in from your note:

   | Key | Value |
   |---|---|
   | `SPRING_DATASOURCE_URL` | `jdbc:postgresql://HOST/neondb?sslmode=require` (Neon's host, in Java's form: `jdbc:` in front, no user or password in it) |
   | `SPRING_DATASOURCE_USERNAME` | `neondb_owner` |
   | `SPRING_DATASOURCE_PASSWORD` | Neon's password |
   | `CHESS_INSIGHTS_OWNER_PASSWORD_HASH` | the `$2a$12$…` line from step 3 |

3. Click **Apply**. The first build takes about 5 to 10 minutes; the
   **Logs** tab shows it. It's live when the log says
   `Started ChessInsightsApplication` and Render shows **Live**.
4. Open the address Render gives (like `https://chess-insights.onrender.com`).
   Your dashboard should be there, with your games. Click **Sign in**,
   name `owner`, and your password.

From now on every merge to `main` deploys by itself.

## 5. The keep-awake visit

In **hpanel.hostinger.com**, open the website, then **Advanced**, then
**Cron Jobs**:

- **Type:** Custom
- **Command:** `curl -fsS https://YOUR-ADDRESS.onrender.com/ping > /dev/null`
- **Schedule:** every 10 minutes (`*/10 * * * *`)

Save it. The backup, without Hostinger: a free cron-job.org job calling
the same address every 10 minutes.

To check it works: after a quiet hour, the site still opens at once.

## If something goes wrong

| What you see | What it means |
|---|---|
| Render's log: `Could not resolve placeholder 'SPRING_DATASOURCE_URL'` (or another key) | That value is missing in Render's **Environment** settings. Add it; Render redeploys. |
| `password authentication failed` | The Neon password or user is wrong in Render's settings. |
| `Connection to … refused` or `UnknownHost` | `SPRING_DATASOURCE_URL` isn't `jdbc:postgresql://HOST/neondb?sslmode=require`. |
| `Migration … checksum mismatch` | The restore and the code disagree. Ask before changing anything. |
| The site takes a minute to open | The cron job isn't running, so Render put the app to sleep. Check the cron job's log in hPanel. |
| You can't import online | Sign in first. Only the owner imports online. |

## What runs where

| | Laptop | Online |
|---|---|---|
| Settings | `application.properties` + `local.properties` | `application.properties` + `application-prod.properties` + Render's settings |
| Database | local PostgreSQL 17 | Neon, PostgreSQL 17 |
| Stockfish | `stockfish.path` in `local.properties` | `/usr/games/stockfish` in the image |
| Who may change data | anyone | the owner, signed in |
