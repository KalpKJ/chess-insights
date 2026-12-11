# Lesson 36: a public site where only you can change things

Once Chess Insights is on the internet, anyone can open it. Reading is
fine: that's the point. But today anyone could also:

- import any Chess.com player, filling the free 0.5 GB database and making
  Stockfish work for hours;
- answer your drill cards, moving them between boxes and breaking your
  streak.

So #32 starts with a sign-in for one person, the **owner**.

## The rule

| | Laptop and tests (no owner set) | Online (owner set) |
|---|---|---|
| Read any page | anyone | anyone |
| Import | anyone | owner only, signed in |
| Answer a drill | saved | judged for anyone, **saved only for the owner** |

The switch is one setting: `chess-insights.owner.password-hash`. Empty
(on the laptop), nothing changes from before. Set (on Render), the rule
above applies. `Ownership` holds it in one method:

```java
public boolean mayWrite() {
    return !ownerMode || signedIn();
}
```

## Spring Security, in brief

Adding `spring-boot-starter-security` puts a chain of filters in front of
every request. `SecurityConfiguration` tells it:

```java
http.authorizeHttpRequests(requests -> {
    if (ownerMode) {
        requests.requestMatchers(HttpMethod.POST, "/import").hasRole("OWNER");
    }
    requests.anyRequest().permitAll();
});
http.formLogin(login -> login.loginPage("/login") ...);
```

A visitor who posts the import form is sent to `/login` before the
controller ever sees it. The drill's answer is open to everyone, and the
controller asks `ownership.mayWrite()` before saving. That's why a visitor
gets a verdict without changing anything.

## Never the password, only its hash

The owner's password is stored nowhere, not even on Render. Render keeps a
**BCrypt hash**: a one-way scramble that can check a password but can't be
turned back into one. BCrypt is slow on purpose (2¹² rounds here), so
someone who stole the hash couldn't try billions of guesses.

To make the hash, `scripts/HashPassword.java` asks for the password
without showing it and prints only the hash. `docs/deploy.md` shows how to
run it.

## CSRF: why every form now carries a token

Suppose you're signed in, and another website contains a hidden form that
posts to your app's `/import`. Your browser would send your sign-in cookie
along. That's **cross-site request forgery** (CSRF).

The defence: every form that posts carries a secret token that only this
app's own pages know. A POST without the right token gets **403
Forbidden**. Thymeleaf adds the token to every `<form method="post"
th:action=...>` by itself. Two places needed help:

- **The drill board's final click** used `formmethod="post"` on a button
  in a GET form, and the token only goes into forms that post. The move's
  button now points at a separate, empty posting form, using HTML's
  `form="drill-answer"` attribute. The click submits that form, token
  included.
- **`drill.js`** sends its POST with `fetch`, so it reads the token from a
  `<meta>` tag and puts it in the header Spring expects.

## A testing detail

Page tests (`@WebMvcTest`) load only web pieces, and normally they'd get
Spring's default security: every page needing a login. So
`SecurityConfiguration` also implements `WebMvcConfigurer` (it registers
the `/login` page), which makes the page tests load it and run under the
real rules. Tests that post now add `.with(csrf())`.

## Try it

- Run the app with an owner set (`docs/deploy.md`), open a drill without
  signing in, answer it, and check `drill_answers` didn't change.
- In your browser's developer tools, delete the `_csrf` field from the
  import form and submit it: 403.
