# Sprint 0: Foundations

**Dates:** 26–27 November 2026
**Goal:** everything needed to build features test-first, in small reviewed
steps: tests, CI, architecture, workflow and a backlog.

## Review: what shipped

| Issue | What | Pull request |
|---|---|---|
| #6 | Testing: unit, web slice, integration and smoke tests, a separate test database | #1, #2 |
| #7 | CI: every pull request and push to `main` builds and runs all tests | #3 |
| #8 | Architecture diagrams: context, containers, components, a request sequence | #4 |
| #9 | Workflow: sprints, Definition of Done, PR and issue templates | #5 |

Also done:

- Backlog: 29 issues across seven sprint milestones; every user story has
  Given/When/Then acceptance criteria.
- Project board with To do, In progress, Review and Done.
- Lesson 2: testing and test doubles.

Numbers at the end of the sprint: 5 tests, all passing; CI takes about a
minute.

**Not finished:** #10, the board's automations (moving an issue to Done when
its pull request merges). GitHub's API can't switch them on, so they're a
manual step in the board settings. Carried into sprint 1.

## Retro

**Went well**

- Every change went through a branch, a pull request and a review.
- CI passed on its first run, so the test database setup works on a clean
  machine, not only this one.
- Splitting the home page into controller and repository before the sprint
  began made it testable with a stub straight away.

**To improve**

- Some pull requests were stacked (#2 on #1, #3 on #2), which meant merging
  in a strict order. Next time, branch from `main` whenever the work allows.
- Only one test (`HomePageTest`) was seen failing before it was trusted.
  From sprint 1, test-first makes that automatic: every test fails before
  its code exists.
- Tests here were written after the code (it already existed). Sprint 1 is
  the first real red-green-refactor.

**Actions for sprint 1**

- Write each test before its code, and commit it red.
- Branch from `main` by default; stack only when one change truly needs
  another.
