# Lesson 7: talking to Chess.com

So far the app has only talked to its own database. This lesson is about
the first time it talks to **someone else's server**: Chess.com, to download
your games. That's the job of the `chesscom` package.

## The API we're calling

Chess.com has a free, public, read-only **API** (application programming
interface): web addresses that answer with data instead of web pages. Two
of them matter:

| Address | Answers with |
|---|---|
| `https://api.chess.com/pub/player/{username}/games/archives` | The list of months the player has games in |
| `https://api.chess.com/pub/player/{username}/games/{YYYY}/{MM}` | Every game the player finished that month |

The answers are **JSON**, a text format for data that most APIs use:

```json
{
  "archives": [
    "https://api.chess.com/pub/player/alice_test/games/2026/09",
    "https://api.chess.com/pub/player/alice_test/games/2026/10"
  ]
}
```

`{ }` is an object (named fields), `[ ]` is a list, text is in double quotes,
numbers and `true`/`false` aren't. A month of games is a list of objects with
fields like `"time_class": "blitz"` and `"end_time": 1791000000` (seconds
since 1 January 1970, the usual way computers store a moment).

Before writing any code, the real API was called once from the terminal to
check what it actually sends (lesson 4's rule: design from real data):

- the archives list is a list of **web addresses**, not dates;
- an unknown username gets status **404 Not Found** and a little JSON message;
- an **aborted** game's PGN claims `[Result "1/2-1/2"]`, like a draw; only
  each player's `"result": "aborted"` says otherwise. That's noted on #43,
  where the import decides which games to keep.

## One interface, and what's behind it

```java
public interface ChessComClient {
    List<YearMonth> archiveMonths(String username);
    List<ChessComGame> games(String username, YearMonth month);
}
```

This is everything the rest of the app will ever know about Chess.com. No
HTTP, no JSON, no web addresses. It's the same move as the repositories in
lesson 1 (dependency inversion), and for the same reason: when we build the
import service (#43), its tests will hand it a **stub** `ChessComClient`
that returns saved games, so they never touch the network.

`YearMonth` is Java's type for "a month in a year" (2026-10), which is
exactly what an archive is.

### Two kinds of record: the wire and the app

Chess.com's JSON names fields its own way (`time_control`, `end_time`, a
player's id is `@id`), and gives times as numbers. The app shouldn't have to
care. So there are two sets of records:

| | Where | Shape |
|---|---|---|
| **The wire format** | `ChessComJson` (package-private) | Exactly Chess.com's JSON: `@JsonProperty("time_control")`, `long endTime` |
| **The app's view** | `ChessComGame`, `ChessComPlayer` (public) | Java names and types: `timeControl`, `Instant endedAt` |

`ChessComJson.Game.toGame()` converts one into the other. If Chess.com ever
renames a field, only `ChessComJson` changes. Keeping an outside system's
naming at the edge of your code like this is sometimes called an
**anti-corruption layer**: their quirks don't leak into your code.

`@JsonIgnoreProperties(ignoreUnknown = true)` tells the JSON reader
(**Jackson**, which Spring Boot includes) to skip fields we don't use, like
`accuracies` and `tcn`. Without it, a new field added by Chess.com could
break our app.

## HttpChessComClient, line by line

```java
@Component
class HttpChessComClient implements ChessComClient {

    HttpChessComClient(RestClient.Builder builder,
                       @Value("${chess-com.base-url}") String baseUrl,
                       @Value("${chess-com.user-agent}") String userAgent,
                       Sleeper sleeper) {
        this.rest = builder
                .baseUrl(baseUrl)
                .defaultHeader(HttpHeaders.USER_AGENT, userAgent)
                .build();
```

- **`RestClient`** is Spring's tool for calling web APIs: build a request,
  send it, turn the JSON answer into a Java object. Spring Boot provides a
  ready-made `RestClient.Builder`; we add our settings and `build()` it.
- **`@Value("${chess-com.base-url}")`** fills a constructor argument from
  `application.properties`. The address lives in settings, not code, so
  tests can point the client at a pretend server instead.
- **`User-Agent`** is an HTTP **header**: a line of information sent with
  every request. This one says which program is calling (`chess-insights/0.1`).
  Chess.com asks API users to send one, so they can tell callers apart. It's
  deliberately generic; `application.properties` explains how to add a way
  to contact you if you want to.

```java
return rest.get()
        .uri("/player/{username}/games/archives", username)
        .retrieve()
        .onStatus(status -> status.value() == 404, (request, response) -> {
            throw new ChessComPlayerNotFoundException(username);
        })
        .body(ChessComJson.Archives.class);
```

Read it as a sentence: *GET this address, fill in `{username}`, and when the
answer arrives, if it's a 404 throw "player not found", otherwise turn the
JSON body into an `Archives` record.* `{username}` is filled in safely: a
username with odd characters is **encoded** so it can't break the address.

### HTTP status codes the client handles

| Status | Means | The client... |
|---|---|---|
| **200 OK** | Here's the data | returns it |
| **404 Not Found** | No such player | throws `ChessComPlayerNotFoundException` |
| **429 Too Many Requests** | You're calling too fast | waits, then tries again |
| **5xx** (e.g. 503) | Chess.com has a problem | throws `ChessComUnavailableException` |
| (no answer at all) | Network down | throws `ChessComUnavailableException` |

The two exceptions are ours, with plain messages, so the import page (#44)
can show a sensible sentence instead of a stack trace.

### Being polite: waiting when asked

Public APIs limit how fast you may call them. When Chess.com says **429**,
the polite thing is to wait and try again, which is called **backing off**:

```java
} catch (HttpClientErrorException.TooManyRequests e) {
    if (attempt == MAX_ATTEMPTS) {
        throw new ChessComUnavailableException("Chess.com asked us to slow down 4 times in a row", e);
    }
    sleeper.sleep(waitBefore(attempt, e.getResponseHeaders()));
}
```

How long to wait:

- If Chess.com sends a **`Retry-After`** header ("wait 3 seconds"), wait
  exactly that.
- Otherwise wait 1 second, then 2, then 4. Doubling the wait each time is
  called **exponential backoff**. `1L << (attempt - 1)` is a quick way to
  compute 1, 2, 4: shifting the bits of 1 left by 0, 1 or 2 places.
- After 4 attempts, give up with `ChessComUnavailableException`, rather than
  hammering the server forever.

## The Sleeper, and why waiting is an interface

The client doesn't call `Thread.sleep` directly. It asks a `Sleeper`:

```java
interface Sleeper {
    void sleep(Duration duration);
}
```

In the running app, `ThreadSleeper` really waits. In tests, a **spy** takes
its place: it waits for nothing and just records what it was asked:

```java
static class SleeperSpy implements Sleeper {
    final List<Duration> waits = new ArrayList<>();
    public void sleep(Duration duration) { waits.add(duration); }
}
```

So a test can check "it waited 1 second, then 2" in a few milliseconds:

```java
assertThat(sleeper.waits).containsExactly(Duration.ofSeconds(1), Duration.ofSeconds(2));
```

That's the fourth kind of test double in the project (lesson 2): a **spy**
records how it was used, so the test can check the calls afterwards.

## Testing without the internet: MockRestServiceServer

```java
@RestClientTest(HttpChessComClient.class)
@TestPropertySource(properties = {
        "chess-com.base-url=https://api.chess.test/pub",
        "chess-com.user-agent=chess-insights-test/1.0"})
class HttpChessComClientTest {

    @Autowired
    private MockRestServiceServer chessCom;
```

- **`@RestClientTest`** is a slice test (like `@WebMvcTest` and `@JdbcTest`):
  it starts only the client and what it needs.
- **`MockRestServiceServer`** is a pretend Chess.com. Each test tells it
  what request to expect and what to answer:

```java
chessCom.expect(requestTo("https://api.chess.test/pub/player/alice_test/games/archives"))
        .andRespond(withSuccess(sample("archives.json"), MediaType.APPLICATION_JSON));
```

  The answers come from sample files in `src/test/resources/chesscom/`,
  with made-up players (alice_test, bob_test) but exactly the real API's
  structure, including fields we ignore. `chessCom.verify()` then checks the
  client really made the requests it was supposed to.
- **`@TestPropertySource`** sets the address to `api.chess.test`, a name
  that can't exist on the internet, so a mistake could never reach the real
  site. (Names ending in `.test` are reserved for testing.)

The 9 tests:

| Test | Checks |
|---|---|
| `listsTheMonthsAPlayerHasGamesIn` | archive addresses become 2026-09 and 2026-10 |
| `readsEveryGameInAMonth` | every field of a game is read, with the right types |
| `writesTheMonthWithTwoDigits` | March is asked for as `/2026/03`, not `/2026/3` |
| `saysWhoIsCallingWithAUserAgent` | the header is sent |
| `waitsAsLongAsItIsToldBeforeTryingAgain` | `Retry-After: 3` → waits 3 s, then succeeds |
| `waitsLongerEachTimeWhenNotToldHowLong` | waits 1 s, then 2 s |
| `givesUpAfterBeingToldToSlowDownFourTimes` | 4 tries, 3 waits, then a clear error |
| `reportsAPlayerThatDoesNotExist` | 404 → "Chess.com has no player called ..." |
| `reportsChessComBeingDown` | 503 → `ChessComUnavailableException` |

### Making sure the tests can fail

These tests went green as soon as the code existed, so they were checked the
other way round: the User-Agent line was removed and the attempt limit
changed from 4 to 3, on purpose. Exactly the two tests about those things
failed, then everything was put back. Mutating the code to watch tests fail
is a handy habit whenever a test passes "too easily".

## How it was built

| Commit | Step |
|---|---|
| `chore: add the REST client and its test support` | Libraries |
| `test: expect a Chess.com client that reads archives and games, and minds its manners` | Red: the tests don't even compile, since nothing exists yet |
| `feat: define the Chess.com client interface and the games it returns` | The contract: interface, records, exceptions |
| `feat: call Chess.com's API over HTTP, politely` | Green: all 9 pass |

78 tests in all now.

## Your turn

Look at the real thing in your browser (Chess.com doesn't need a key for
this):

```
https://api.chess.com/pub/player/YOUR_USERNAME/games/archives
```

Then open one of the months it lists. Find the fields the client reads
(`url`, `pgn`, `time_control`, `end_time`, `rated`, `time_class`, `rules`,
`uuid`, and in `white` and `black`: `uuid`, `username`, `rating`, `result`),
and the ones it ignores. Do any of your games have `"rules"` other than
`"chess"`? Those are variants, which the import will skip.
