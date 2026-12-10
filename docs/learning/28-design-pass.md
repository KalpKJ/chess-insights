# 28: The design pass

Story #28 is a pass over every page: one set of colours and fonts, dark mode,
phones, focus and headings, and an accessibility score. Before the look, two
notes left on the story during the sprint.

## Part 1: stale stylesheets, and slow pages

### A file's address names its content

A browser keeps a copy of `/css/app.css` and may not ask for it again, so
after a change some pages showed the old look until a hard reload. Real
visitors would see that after every update.

The fix is to put a hash of the file's content in its address:
`/css/app-1056ad06….css`. Change one byte and the address changes, so the
browser has never seen it and fetches it. An address that never changes its
content can be kept for a year. Spring does both with three settings:

```properties
spring.web.resources.chain.strategy.content.enabled=true
spring.web.resources.chain.strategy.content.paths=/**
spring.web.resources.cache.cachecontrol.max-age=365d
```

and the pages link through Thymeleaf, which fills in the hash:

```html
<link rel="stylesheet" th:href="@{/css/app.css}">
<script th:src="@{/js/htmx.min.js}" defer></script>
```

A plain `href="/css/app.css"` would still work but miss the hash, so
`StaticLinksTest` reads every template and fails if one does that.

### Measuring a whole page

`RequestTimingFilter` wraps every request and logs the app's own time:

```
GET /players/Kalp1610/leaks -> 200 in 61.0 ms
```

It takes its clock and its log as constructor arguments (`LongSupplier`,
`Consumer<String>`), so its test hands it a fake clock and a list, with no
Spring and no waiting. Static files are left out, or the log would be mostly
them.

Then the hunt (the details and numbers are in `docs/performance.md`):

1. The app's time matched the client's, so nothing outside the app was slow.
2. `jstat` showed no garbage collection to speak of.
3. Flight Recorder showed the threads waiting on the database, not working.
4. The database ran the query in 21 ms back to back, but with a pause
   between runs it spiked to a second, without the app involved at all.

So the slowness was the machine: between requests it turns to other work
(OneDrive's sync had used 8.7 hours of CPU), and getting back is slow. The
lesson is the method: **measure at each layer until the time disappears**,
and each tool rules out one suspect.

| Commit | Step |
|---|---|
| `test: expect versioned static files and a timing for each page` | Red |
| `feat: version static files by their content so browsers never keep a stale copy` | Green |
| `feat: log how long the app spends on each page` | Green: 396 tests |
