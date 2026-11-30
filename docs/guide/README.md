# The project guide

A long, illustrated guide to the whole project: what it is, how the app,
database, tests, Git, GitHub and the sprints work, plus a cheat sheet and a
glossary.

- **`chess-insights-guide.html`**: the web edition. Open it in any browser
  (double-click the file). It has a chapter menu, a reading tracker, copy
  buttons on commands, quiz answers you reveal yourself, and a searchable
  glossary.
- **`chess-insights-guide.pdf`**: the printed edition, about 130 A4 pages, with
  every box opened and every answer shown.

## Updating it

The guide is built from the parts in `src/`. Edit a chapter there, then from
the repository root:

```
python docs/guide/src/build.py . docs/guide/chess-insights-guide.html
```

The build also draws the Git history map from the real `git log`, so it's
always current.

To make the PDF, serve the folder and print it with Edge:

```
cd docs/guide
python -m http.server 4401 --bind 127.0.0.1
```

then, in a second terminal:

```
& "C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe" --headless=new --no-pdf-header-footer --virtual-time-budget=8000 --print-to-pdf="C:\dev\chess-insights\docs\guide\chess-insights-guide.pdf" "http://localhost:4401/chess-insights-guide.html?print"
```

`?print` opens every deep dive and shows every quiz answer before printing.
