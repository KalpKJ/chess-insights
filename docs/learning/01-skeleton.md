# Lesson 1: the skeleton

The app does one thing so far. You open http://localhost:8080 and it shows
the name of its database, the PostgreSQL version and the time, all read from
the database. That small page uses every layer the real app will use:

```
browser --GET /--> HomeController --asks--> DatabaseInfoRepository --SQL--> PostgreSQL
browser <--HTML--  home.html      <--record-- JdbcDatabaseInfoRepository <--row--
```

Once this chain works, every later feature is "more of the same": a new URL,
a new query, a new template.

## The files

```
chess-insights/
├── pom.xml                                  the build file
├── local.properties                         your DB password (git ignores it)
├── db/local-setup.sql                       creates the DB account (git ignores it)
└── src/main/
    ├── java/io/github/kalpkj/chessinsights/
    │   ├── ChessInsightsApplication.java    starts everything
    │   └── home/                            everything for the home page
    │       ├── HomeController.java          answers the URL, picks the page
    │       ├── DatabaseInfo.java            the data the page shows
    │       ├── DatabaseInfoRepository.java  the interface: "give me the data"
    │       └── JdbcDatabaseInfoRepository.java  the SQL that answers it
    └── resources/
        ├── application.properties           settings: which database to use
        ├── templates/home.html              the page, with gaps Java fills
        └── static/css/app.css               how the page looks
```

`src/main/java` holds Java. `src/main/resources` holds everything else the
app needs while running. Maven expects this layout, so it finds things
without being told.

Code is grouped by feature: everything for the home page is in the `home`
package. Later there will be `games`, `openings` and so on.

## pom.xml: the build file

Think of it as the project's shopping list and recipe. It says:

- **Who we are:** `groupId` (like a package name for the whole project) and
  `artifactId` (the project's name).
- **Which Java:** `<java.version>21</java.version>`.
- **Which libraries:** each `<dependency>` is a library Maven downloads for
  you. You never copy `.jar` files around by hand.

The `<parent>` block is Spring Boot's. It decides the version of every
library, so they are all tested together. That's why our dependencies have no
`<version>` lines.

The four libraries:

| Library | What it does |
|---|---|
| `spring-boot-starter-webmvc` | Runs a web server and calls your Java when a URL is requested |
| `spring-boot-starter-jdbc` | Gives you `JdbcTemplate`, a tidy way to run SQL from Java |
| `spring-boot-starter-thymeleaf` | Turns HTML templates into pages filled with your data |
| `postgresql` | The driver: the code that speaks PostgreSQL's network protocol |

The driver has `<scope>runtime</scope>`: your code never mentions it
directly, it is only needed when the app runs.

## ChessInsightsApplication.java: the starting point

```java
@SpringBootApplication
public class ChessInsightsApplication {
    public static void main(String[] args) {
        SpringApplication.run(ChessInsightsApplication.class, args);
    }
}
```

It's an ordinary `main` method, like any Java program you've written. The
difference is the one line inside it. `SpringApplication.run` does a lot:

1. Reads `application.properties`.
2. Scans this package and the ones under it for classes with annotations
   such as `@Controller` and `@Repository`.
3. Creates one object of each, and passes in whatever each one asks for in
   its constructor (more on that below).
4. Opens a pool of connections to PostgreSQL.
5. Starts a web server on port 8080 and waits for requests.

The `@SpringBootApplication` annotation is what switches all that on.

## Why four classes for one page?

The first version did everything in `HomeController`: it answered the URL
*and* ran the SQL. That works, but it mixes two jobs. As the app grows, a
controller full of SQL becomes hard to read and impossible to test without a
real database. So the work is split, following two of the SOLID principles:

- **Single responsibility.** `HomeController` only deals with the web.
  `JdbcDatabaseInfoRepository` only deals with SQL.
- **Dependency inversion.** The controller depends on an *interface*,
  `DatabaseInfoRepository`, not on the class that runs SQL. Any class that
  implements the interface can be plugged in: the real one, or a fake one in
  a test that returns made-up data with no database at all.

`CONTRIBUTING.md` lists all five SOLID principles and how this project
applies them.

## DatabaseInfo.java: the data

```java
public record DatabaseInfo(String name, String version, LocalDateTime checkedAt) {
}
```

A **record** is a short way to write an immutable class that only holds data.
This one line gives you a constructor, the methods `name()`, `version()` and
`checkedAt()`, plus `equals`, `hashCode` and `toString`. Records arrived in
Java 16, so your course may not have used them yet.

## DatabaseInfoRepository.java: the interface

```java
public interface DatabaseInfoRepository {
    DatabaseInfo fetch();
}
```

A plain Java interface: "something that can fetch a `DatabaseInfo`". It says
nothing about SQL. "Repository" is the usual name for a class whose job is
reading and writing stored data.

## JdbcDatabaseInfoRepository.java: the SQL

```java
@Repository
class JdbcDatabaseInfoRepository implements DatabaseInfoRepository {
```

`@Repository` tells Spring: "create one of these and keep it." The class is
not `public`: nothing outside the `home` package needs to know it exists.
Everyone else only sees the interface.

### Getting a JdbcTemplate: dependency injection

```java
private final JdbcTemplate jdbc;

JdbcDatabaseInfoRepository(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
}
```

The constructor asks for a `JdbcTemplate`. Spring already made one, connected
to our database, so it passes that in when it creates the repository. This is
called **dependency injection**: a class says what it needs, and something
else supplies it. The class doesn't know the database address or password;
it just gets a ready-to-use object.

You've done the manual version in Java many times:
`new JdbcDatabaseInfoRepository(someJdbcTemplate)`. Spring just does the
`new` for you.

### The query

```java
private static final String SQL = """
        SELECT current_database() AS name,
               version()          AS version,
               localtimestamp     AS checked_at
        """;
```

The SQL sits in a Java text block (the `"""` string that can span lines). It
calls three built-in PostgreSQL functions. `AS name` gives each column a
name, so Java can ask for it by name instead of by position. This is SQL
from your course; Java only carries it to the database.

`localtimestamp` is the current time in the connection's time zone, which the
driver sets to this computer's. The first version used `now()`, which came
back in UTC: the page said 04:08 when it was 23:08 here.

### Running it

```java
@Override
public DatabaseInfo fetch() {
    return jdbc.queryForObject(SQL, (row, rowNumber) -> new DatabaseInfo(
            row.getString("name"),
            row.getString("version"),
            row.getObject("checked_at", LocalDateTime.class)));
}
```

`queryForObject` runs the SQL and expects exactly one row back. The lambda
`(row, rowNumber) -> ...` is the **row mapper**: it turns that row into a
Java object. `row` is a `ResultSet` positioned on the row;
`row.getString("name")` reads the `name` column as a `String`.

It's the same as writing a small class that implements an interface with one
method, `mapRow(ResultSet row, int rowNumber)`. The lambda is the short way
to write that.

If the query returned zero rows or two rows, `queryForObject` would throw an
exception. For many rows, you'll use `jdbc.query(...)`, which returns a
`List`. That comes in lesson 3.

## HomeController.java: the web side

```java
@Controller
class HomeController {

    private final DatabaseInfoRepository databaseInfo;

    HomeController(DatabaseInfoRepository databaseInfo) {
        this.databaseInfo = databaseInfo;
    }
```

`@Controller` tells Spring this class answers web requests. Its constructor
asks for a `DatabaseInfoRepository`, the interface. Spring finds the one class
that implements it (`JdbcDatabaseInfoRepository`) and passes that in.

```java
@GetMapping("/")
String home(Model model) {
    model.addAttribute("db", databaseInfo.fetch());
    return "home";
}
```

`@GetMapping("/")` means: when a browser asks for `/` (the home page), call
this method. A browser asking for a page is a **GET request**. Later, forms
that change data will use POST, with `@PostMapping`.

`Model` is like a `Map<String, Object>`. The method fetches the data, puts it
in the model as `db`, and returns the template's name. Spring finds
`templates/home.html`, fills it in, and sends the HTML to the browser.

## home.html: the template

It's a normal HTML page, plus a few `th:` attributes:

```html
<dd th:text="${db.name()}">chess_insights</dd>
```

`th:text` says: replace this element's text with the value of the expression.
`${db.name()}` calls `name()` on the record we put in the model as `db`. The
`chess_insights` inside the tag is only a placeholder, so the file still
looks sensible if you open it directly in a browser.

```html
<dd th:text="${#temporals.format(db.checkedAt(), 'yyyy-MM-dd HH:mm:ss')}">
```

`#temporals` is a helper for dates and times. It formats the time the
database gave us.

The page links `/css/app.css`. Files in `resources/static` are sent as they
are, so `static/css/app.css` is served at `/css/app.css`.

## application.properties: settings

```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/chess_insights
spring.datasource.username=chess_insights
spring.config.import=optional:file:./local.properties
```

- The URL says: PostgreSQL, on this computer (`localhost`), on port 5432 (its
  default), database `chess_insights`.
- The app logs in as its own account, `chess_insights`, not as the all-powerful
  `postgres` account. If the app ever has a bug, it can only touch its own
  database.
- The password isn't here. The last line pulls in `local.properties`, which
  git ignores, so the password never reaches GitHub. `local.properties.example`
  is committed instead, showing what the file should contain.

## Your turn

Add a fourth line to the page: **how big the database is on disk**.

PostgreSQL has two functions for it:

- `pg_database_size(current_database())` returns the size in bytes.
- `pg_size_pretty(...)` turns bytes into text like `7537 kB`.

You'll touch all three layers:

1. **SQL** in `JdbcDatabaseInfoRepository`: add a fourth column, named with
   `AS size`, and read it in the row mapper with `row.getString("size")`.
2. **Java** in `DatabaseInfo`: add a `String size` field to the record.
3. **HTML** in `home.html`: add a `<dt>` and a `<dd>`, using `${db.size()}`.

Do it on a branch, as `CONTRIBUTING.md` describes:

```
git switch -c feature/home-database-size
```

Restart the app and reload the page. If something breaks, read the error in
the terminal from the top: the first line usually names the problem. Then
tell me what you wrote and what happened, and I'll review it before you
commit.
