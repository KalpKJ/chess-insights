# Lesson 11: the import page

The import works (lesson 10), but only from a test. This lesson puts it on a
page: type a Chess.com username, press **Import**, see what happened. It's
the first page that **changes** the database, which brings three new ideas:
forms that POST, the Post/Redirect/Get pattern, and sessions.

## GET and POST

A browser asks a server for things with a **method**:

| Method | Means | Example here | Safe to repeat? |
|---|---|---|---|
| `GET` | "Show me" | `GET /import` shows the form | Yes: nothing changes |
| `POST` | "Do this" | `POST /import` runs an import | No: it acts every time |

A link or a typed address is always a GET. A form says which method it
uses:

```html
<form th:action="@{/import}" method="post">
  <label for="username">Chess.com username</label>
  <input id="username" name="username" type="text" required maxlength="25" th:value="${username}">
  <button type="submit">Import</button>
</form>
```

- `name="username"` is the key the typed text is sent under: the browser
  sends `username=alice` in the request's body.
- `<label for="username">` ties the label to the box with `id="username"`.
  Clicking the label puts the cursor in the box, and screen readers read the
  label out.
- `required` and `maxlength` let the browser catch an empty box before
  sending. The server checks again anyway: anyone can send a request
  without using the form.
- `th:value="${username}"` puts back what was typed after a mistake, so
  the user can fix a typo without retyping the whole name.

## The controller

```java
@GetMapping("/import")
String page() {
    return "import";
}

@PostMapping("/import")
String importGames(@RequestParam String username, RedirectAttributes flash) {
    String typed = username.strip();
    ...
    return "redirect:/import";
}
```

- `@GetMapping` and `@PostMapping`: the same address, `/import`, does two
  different things depending on the method.
- `@RequestParam String username`: Spring takes `username` out of the
  form's data and passes it in.
- `strip()` removes spaces before and after: a name pasted with a trailing
  space should still work.

### Checking the username

```java
private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9_-]{3,25}");
```

A **regular expression**, like the ones in the database's `CHECK`s (lesson
5): 3 to 25 letters, digits, `_` or `-`, which is what Chess.com allows.
`matches()` needs the **whole** text to fit, so `has space` and `../admin`
are refused. That matters: the username goes into a Chess.com address, and
a refusal costs nothing, while a call to Chess.com costs a request.

### Turning problems into messages

```java
try {
    flash.addFlashAttribute("summary", importer.importGames(typed));
} catch (ChessComPlayerNotFoundException e) {
    flash.addFlashAttribute("error", "Chess.com has no player called " + typed + ". Check the spelling and try again.");
} catch (ChessComUnavailableException e) {
    flash.addFlashAttribute("error", "Chess.com can’t be reached right now. ...");
}
```

These are the two exceptions lesson 10 left for "the caller" to handle.
This is the caller. Each one becomes a sentence a person can act on.
"Stores nothing" for an unknown player comes for free: the service asks
Chess.com for the player's months **before** saving anything, and that
first question is the one that fails.

## Post/Redirect/Get

If the POST answered with the page directly, pressing **Reload** afterwards
would make the browser offer to send the form again, and import again. So
the POST answers with a **redirect** instead:

```mermaid
sequenceDiagram
    participant B as Browser
    participant C as ImportController
    participant S as GameImporter
    B->>C: POST /import (username=alice)
    C->>S: importGames("alice")
    S-->>C: ImportSummary
    C-->>B: 302 Found, Location: /import (and the summary, as flash)
    B->>C: GET /import
    C-->>B: import.html, with the summary
    Note over B: Reload now repeats the GET: it shows the page, imports nothing
```

`302` is the "go and look over there" status. The browser follows it on
its own, with a GET.

### Flash attributes and the session

A redirect starts a **new request**, and requests don't remember each
other. So how does the summary get from the POST to the GET?

`RedirectAttributes.addFlashAttribute` stores it in the user's **session**:
a small storage area on the server, one per browser, found again through a
**session id** the browser sends back with each request. A flash value lives
for exactly one more request: the GET picks it up and puts it in the model,
then it's gone. Reload, and the message disappears.

### A bug the browser found

Trying the page in a real browser showed this address after the redirect:

```
http://localhost:8090/import;jsessionid=6C1A…
```

On a first visit the browser has no session cookie yet, so Tomcat (the web
server inside Spring Boot) played safe and also wrote the session id into
the address. That's a security problem: addresses are kept in history,
bookmarks and server logs, and anyone who reads the id can use the session.
The fix is one line in `application.properties`:

```properties
server.servlet.session.tracking-modes=cookie
```

Now the id only ever travels in a **cookie**, a value the browser stores and
sends back by itself, and never shows.

It had to be tested with the **real** server. MockMvc (used by the slice
tests) doesn't do what Tomcat does, so `SessionTrackingTest` starts the
whole app on a random port and uses Java's own `HttpClient`, which doesn't
follow redirects unless told to, so the test can look at the redirect
itself:

```java
assertThat(response.statusCode()).isEqualTo(302);
assertThat(response.headers().firstValue("Location")).hasValueSatisfying(location ->
        assertThat(location).doesNotContainIgnoringCase("jsessionid"));
```

The test failed first, then the property made it pass.

## The template

```html
<p class="message error" role="alert" th:if="${error}" th:text="${error}">...</p>

<p class="message" role="status" th:if="${summary}"
   th:text="|Imported ${username}: ${summary.added() == 1 ? '1 new game' : summary.added() + ' new games'} added.|">
```

- `th:if` shows the element only when the value is there: on a first
  visit neither message appears.
- `|...|` is a Thymeleaf **literal substitution**: text with `${...}`
  values mixed in.
- `condition ? a : b` picks `a` or `b`, as in Java, so it never says
  "1 new games".
- `role="alert"` and `role="status"` make screen readers announce the
  message when it appears.

**Escaping:** `th:text` turns characters like `<`, `"` and `'` into safe
codes (`&lt;`, `&quot;`, `&#39;`), so a username can never inject HTML into
the page. That's also why the messages use the typographic apostrophe `’`
rather than `'`: the test looks for the text exactly as it's sent.

The page shows only how many games were **added**. The full breakdown
(already stored, skipped, failed and why) and the home page totals are #18.

## Depending on an interface

The controller needs the import, but its tests shouldn't touch Chess.com or
the database. So the first commit put the service behind an interface:

```java
public interface GameImporter {
    ImportSummary importGames(String username);
}

public class GameImportService implements GameImporter { ... }
```

`ImportController` asks for a `GameImporter`. In the app, Spring hands it
the real `GameImportService`. In `ImportPageTest`, a `@TestConfiguration`
hands it a `StubGameImporter` that returns or throws whatever the test
chooses. This is the **D** in SOLID (Dependency Inversion): depend on what
something does, not on which class does it.

Spring keeps one stub for every test in the class, so each test starts with
`importer.reset()` in a `@BeforeEach`, or one test's setup would leak into
the next.

### Following the redirect in a test

MockMvc doesn't follow redirects, so the tests do what the browser does:

```java
MvcResult posted = mvc.perform(post("/import").param("username", username))
        .andExpect(redirectedUrl("/import"))
        .andReturn();
return mvc.perform(get("/import").flashAttrs(posted.getFlashMap()));
```

`getFlashMap()` holds what the POST left for the next request, and
`flashAttrs` hands it to the GET.

**Mutation check:** without `strip()`, exactly `ignoresSpacesAroundTheUsername`
failed.

## How it was built

| Commit | Step |
|---|---|
| `refactor: put the import service behind a GameImporter interface` | Make room for a stub |
| `test: expect an import page that imports, explains mistakes and links from home` | Red: 13 page tests, 1 home test |
| `test: expect typographic apostrophes in the page's messages` | Match `th:text`'s escaping |
| `feat: import a player's games from a username form` | Green |
| `feat: lay out the import form and its messages` | CSS |
| `feat: link the import page from the home page` | |
| `test: expect the session id never to appear in an address` | Red, found in the browser |
| `fix: track sessions by cookie only, never in the address` | Green |

135 tests in all now.

## Your turn

Run the app, open <http://localhost:8090/import> and import **your own**
games. While it runs, think about why the page can't say "37% done" yet: the
whole import happens inside one request, and the browser sees nothing until
it finishes. How could the page show progress? (Hint: more than one request.)
