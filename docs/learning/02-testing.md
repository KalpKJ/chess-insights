# Lesson 2: testing

The app now has five tests. Together they check the home page at every
level: the controller alone, the HTML it produces, the SQL, and the app as a
whole. From now on, every feature starts with a test.

Run them all with:

```
mvn test
```

In IntelliJ, the green arrow next to any test class or method runs just that
one. GitHub runs all of them on every pull request.

## Why bother

A test is a small program that uses your code and checks the result. Once
it exists, it runs in seconds, forever. That buys three things:

1. **You find out at once when something breaks**, instead of a week later
   while clicking around.
2. **You can change code without fear.** Refactoring (lesson 1 split one
   class into four) is safe when the tests still pass afterwards.
3. **Tests explain the code.** `givesTheTemplateTheDatabaseInfo` tells a
   reader what the controller promises, in a form that can't go out of date.

## The shape of a test: arrange, act, assert

```java
@Test
void givesTheTemplateTheDatabaseInfo() {
    ExtendedModelMap model = new ExtendedModelMap();   // arrange: set things up

    controller.home(model);                            // act: do the one thing

    assertThat(model.getAttribute("db")).isEqualTo(INFO);  // assert: check the result
}
```

Every test has these three parts, separated by a blank line. One test checks
one behaviour, and its name says which, as a sentence: "(the controller)
gives the template the database info".

`@Test` marks a method as a test for JUnit, the test runner. `assertThat(...)`
comes from AssertJ, and reads like English: `assertThat(view).isEqualTo("home")`.
If the check fails, the test fails and prints what it expected and what it got.

## Four kinds of test, from fast to slow

| Test | What it starts | Speed | Checks |
|---|---|---|---|
| `HomeControllerTest` | Nothing: plain Java | ~0.1 s | The controller's logic |
| `HomePageTest` | The web layer and templates | ~0.6 s | The HTML a browser gets |
| `JdbcDatabaseInfoRepositoryTest` | The database layer and PostgreSQL | ~0.5 s | The SQL |
| `ChessInsightsApplicationTest` | Everything | ~3 s | The app starts at all |

Fast tests are cheap, so most tests should be fast ones. Slow tests catch
what fast ones can't (a typo in the SQL, a template that doesn't render), so
you want a few of them too. That balance is the **test pyramid**: many unit
tests at the bottom, fewer integration tests above, one or two whole-app
tests at the top.

### 1. Unit test: `HomeControllerTest`

```java
private final HomeController controller =
        new HomeController(new StubDatabaseInfoRepository(INFO));
```

No Spring at all. The test creates the controller with `new`, exactly as you
would in any Java program, and hands it a stand-in repository. This is where
lesson 1's split pays off: because the controller takes an *interface*, the
test can pass it anything that implements it.

### 2. Web slice test: `HomePageTest`

```java
@WebMvcTest(HomeController.class)
@Import(HomePageTest.StubRepository.class)
class HomePageTest {

    @Autowired
    private MockMvc mvc;
```

`@WebMvcTest` starts only the web part of Spring: this controller, Thymeleaf
and the templates. No database, no other features. That's a "slice" of the
app.

`MockMvc` pretends to be a browser without starting a real server:

```java
mvc.perform(get("/"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("test_db")));
```

"Send GET /. Expect status 200 (OK). Expect the HTML to contain `test_db`."

The repository is still a stub, handed to Spring by the small
`@TestConfiguration` class at the bottom of the file. `@Autowired` asks Spring
to fill the `mvc` field; in tests that's normal, because JUnit, not you,
creates the test object.

### 3. Integration test: `JdbcDatabaseInfoRepositoryTest`

```java
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class JdbcDatabaseInfoRepositoryTest {
```

This one runs the real SQL on a real PostgreSQL. Three annotations:

- `@JdbcTest` starts only the database part of Spring, and wraps each test in
  a transaction that is **rolled back** at the end. Whatever a test inserts
  disappears afterwards, so tests can't affect each other.
- `@AutoConfigureTestDatabase(replace = NONE)` stops Spring swapping in an
  in-memory database. We want PostgreSQL, because PostgreSQL's SQL is what
  we're testing.
- `@ActiveProfiles("test")` loads `application-test.properties`, which
  points at `chess_insights_test`. Tests never touch your real database.

```java
assertThat(info.name()).isEqualTo("chess_insights_test");
```

This line also proves the test really is on the test database.

### 4. Smoke test: `ChessInsightsApplicationTest`

`@SpringBootTest` starts the whole app. The test method is empty: if any
class is wired wrongly, the app fails to start and the test fails before
reaching it. It's called a smoke test after switching on a new machine and
checking nothing catches fire.

## Test doubles: dummy, stub, fake, mock

A **test double** is a stand-in for a real part, like a stunt double. There
are a few kinds, and using the right name matters in a code review:

| Double | What it does | Example in this project |
|---|---|---|
| **Dummy** | Passed in only because a method needs an argument. Never used. | (none yet) |
| **Stub** | Returns a canned answer. No logic. | `StubDatabaseInfoRepository` |
| **Fake** | Really works, but in a simpler way. | Coming in sprint 2: an in-memory `FakeGameRepository` that stores games in a `List` |
| **Mock** | Records calls so the test can check they happened. | Maybe once: "the importer saved 3 games" |

Our repository double is a **stub**, not a fake: it hands back whatever
`DatabaseInfo` it was given and has no logic of its own.

Mocks get used sparingly here. A test that checks "method X was called with
Y" breaks whenever the code is reorganised, even if the result is still
correct. A test that checks *what came out* survives a refactor.

The one place doubles are never used is the SQL. A stub can't tell you
whether your `JOIN` is right; only PostgreSQL can.

## Watching a test fail

A test that can't fail is worthless. When `HomePageTest` was written, its
expected text was changed on purpose to `not_the_db`, and the test went red:

```
Tests run: 1, Failures: 1
```

Then it was changed back. In test-driven development you get this for free,
because the test is written before the code, so it fails first.

## Test-driven development, from here on

Every feature follows the same three steps:

1. **Red.** Write a test for the behaviour you want. Run it: it fails, because
   the code doesn't exist yet. Commit it as `test: ...`.
2. **Green.** Write the least code that makes it pass. Commit as `feat: ...`.
3. **Refactor.** Tidy up names and structure. The tests stay green.

Writing the test first makes you decide what the code should do before
deciding how. It also means every line of code exists because a test needed
it.

## Your turn

The lesson 1 exercise, the database size on the home page, is now issue #11,
and it's done test-first:

1. On a branch `feature/home-database-size`:
2. **Red:** in `JdbcDatabaseInfoRepositoryTest`, assert that `info.size()`
   ends with `"kB"` or `"MB"` (`assertThat(info.size()).matches(".*(kB|MB)")`).
   In `HomePageTest`, give the stub a size like `"7537 kB"` and expect it in
   the page. Neither compiles yet, because `DatabaseInfo` has no `size`. That
   counts as red.
3. **Green:** add `size` to the record, the SQL and the template, as lesson 1
   describes, until `mvn test` passes.
4. Open a pull request that says `Closes #11`.
