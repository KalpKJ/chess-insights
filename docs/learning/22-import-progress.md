# Lesson 22: an import in the background, and htmx

#52 came from the Sprint 2 retro: importing your 3,130 games took about five
minutes inside one request, and the page showed nothing until the end. Now
the request answers at once, the import runs on another **thread**, and the
page shows its progress, asking for it again every two seconds with **htmx**.

## One request, then many

Before:

```
POST /import ──── 5 minutes of importing ────► page with the summary
```

After:

```
POST /import ─► start the import on another thread ─► redirect to /import?username=…   (instant)
GET  /import?username=…           the page, with the progress so far
GET  /import/progress?username=…  just the progress part, every 2 s (htmx)
…                                 until it's done: then the summary, and no more asking
```

## Threads, and an Executor

A **thread** is a line of work the computer runs alongside others. Every
request runs on one of the web server's threads; if the import ran on it,
that thread (and the browser waiting on it) would be stuck for five minutes.

Java hands work to other threads through an **`Executor`**: "here's a job,
run it somewhere". The app's one is a **virtual thread** per import (Java 21):

```java
@Bean(destroyMethod = "close")
Executor importExecutor() {
    return Executors.newVirtualThreadPerTaskExecutor();
}
```

Virtual threads are cheap to start, and an import spends most of its time
waiting on Chess.com and the database, which is exactly what they're good
at.

### Testing without waiting

Code that runs "later, on another thread" is hard to test: the test would
have to wait and hope. So `ImportJobs` asks for an `Executor` instead of
creating threads itself, and the tests hand it their own:

```java
class HoldingExecutor implements Executor {
    public void execute(Runnable task) {
        if (holding) waiting.add(task); else task.run();
    }
    ...
}
```

By default it runs the job **at once, on the test's own thread**. After
`hold()`, jobs wait until the test says `runAll()`. So a test can start an
import, look at the page while it's "running", then let it finish, with no
real threads and no clock. Dependency injection again (lesson 14's clock):
whatever the code would get from the outside world, a test can stand in for.

## Progress, safely shared

```java
private final Map<String, ImportProgress> progress = new ConcurrentHashMap<>();
```

Two kinds of thread touch this map at once: the import's, writing progress,
and every request asking for it. A plain `HashMap` can be corrupted by that;
a **`ConcurrentHashMap`** is built for it.

Each entry is an **`ImportProgress` record**, and a record never changes. Each
step makes a new one and swaps it in:

```java
progress.computeIfPresent(key, (k, p) -> p.withGame(added));
```

So a reader always sees a whole picture, never "month 12, but the games
count from month 11". **Immutable values** are the easiest way to share data
between threads.

### One import at a time

```java
synchronized (this) {
    ImportProgress current = progress.get(key);
    if (current != null && current.running()) {
        return false;
    }
    progress.put(key, ImportProgress.started(username));
}
```

Two clicks at the same moment could both see "nothing running" and both
start. `synchronized` lets only one thread at a time through that block, so
"check, then mark as running" happens as one step. The key is the name in
lower case, so `alice` and `Alice` are the same player.

### Errors on another thread

An exception thrown on the import's thread wouldn't reach the page: nobody
is waiting there to catch it. So `ImportJobs` catches it and keeps it in the
progress (`failed(e)`), and the page turns it into the same plain message as
before ("Chess.com has no player called …").

## Hearing how it's going: a listener

The import service didn't report anything while it worked. Now it takes an
**`ImportListener`** and tells it each month and each game:

```java
listener.monthStarted(month, m + 1, months.size());
...
listener.gameSaved(isNew);
```

Both methods are `default` and do nothing, and `GameImporter` keeps its old
one-argument `importGames(username)` as a default that passes
`ImportListener.NONE`. So code that doesn't care about progress didn't change.

## htmx: part of a page, again and again

htmx is a small JavaScript library you **don't write JavaScript for**: you
add attributes to HTML.

```html
<section id="import-progress"
         hx-get="/import/progress?username=Kalp1610"
         hx-trigger="every 2s"
         hx-swap="outerHTML">
  … month 9 of 38 (July 2024) …
</section>
```

- **`hx-get`**: ask the server for this address…
- **`hx-trigger="every 2s"`**: …every two seconds…
- **`hx-swap="outerHTML"`**: …and put the answer in place of this whole element.

The server's answer is the same `<section>`, freshly filled in. Thymeleaf can
send just that part of the template: `return "import :: progress";` returns
only the element marked `th:fragment="progress"`.

### Stopping

While the import runs, the section carries the three `hx-` attributes. Once
it's done, the copy the server sends **doesn't**:

```html
th:hx-get="${progress != null and progress.running()} ? @{/import/progress(username=${username})} : null"
```

`th:` in front of any attribute name sets that attribute; `null` leaves it
out. A finished import's section has no `hx-get`, so the browser stops asking:
the polling ends itself, with no "stop" code anywhere.

### Without JavaScript

With JavaScript off, htmx doesn't run, and the page shows a "Reload to see
how far it has got" link inside `<noscript>`. The address carries the
username, so reloading always shows the latest progress.

## Keeping a copy of htmx

At planning you chose to keep htmx in the repository, not load it from
someone else's site. It was downloaded once from the npm registry (version
2.0.11), its published **checksum** (sha512) was compared before using it,
and `THIRD_PARTY_NOTICES.md` records the version, the source, the file's own
SHA-256 and the licence (Zero-Clause BSD: use it for anything). A line in
`.gitattributes` stops Git changing its line endings, so the file stays
byte-for-byte as published.

## On real data

You imported your history again through the page. It showed "month 9 of 38
(July 2024)…", then "month 20 of 38 (June 2025)…", asking for progress every
two seconds, and finished with **3 new games** (played since the last import),
3,130 already stored, 10 skipped, 0 failed. Then it stopped asking.

A second import of the same player while the first ran was refused: the
counts carried on instead of starting again.

After it finished, the `GamesImported` event refreshed the leaks' saved
summary (lesson 19): after 1.e4 as Black it now counts 1,145 games, matching
a live count.

Found by looking: the page echoed the name in whatever case the address used
("KALP1610"), and the progress bar's text for screen readers was the template's
example, "month 3 of 50". Both fixed.

## How it was built

| Commit | Step |
|---|---|
| `chore: keep htmx 2.0.11 in the repository, with its licence noted` | The download, checked |
| `test: expect imports to run in the background and the page to show their progress` | Red: 15 new test cases |
| `test: finish imports a page test left waiting before the next test` | Tests shared one `ImportJobs`; a held import made the next test's refused |
| `feat: tell a listener how an import is going, month by month and game by game` | `ImportListener` |
| `feat: run imports in the background and remember how each is going` | `ImportJobs`, `ImportProgress`, the executor |
| `feat: show an import's progress, updated by htmx every 2 seconds` | The page: green, 317 tests |
| `fix: name the player as their import was started, …` | Found on real data |

**Mutation check:** without the "already running" check, exactly the two
tests about a second import failed (`ImportJobsTest` and the page's).

## Your turn

Open the import page, start an import, and open the browser's developer
tools (F12), Network tab. Watch the `progress` requests arrive every two
seconds, and stop once it's done. Then change `every 2s` to `every 5s` in
`import.html`: what's the trade-off between asking often and asking rarely?
