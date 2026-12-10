# Lesson 30: giving the app a look

#84 is about how the app looks rather than what it does. You asked for a
board like the sample you sent, and pages that look good, the dark theme
especially. This lesson covers the decisions behind the new look and the
CSS that carries them. Part 1 (the board) is in lesson 27's update.

## Decide the feeling before the colours

Before any CSS, three questions went into `PRODUCT.md`: how should it feel,
what should it be like, and what should it not be? Your answers:

- **A calm study room:** a wooden board under a lamp, at night.
- **Friendly like Chess.com**, but not its look.
- **Not a generic SaaS dashboard**, and not neon or "gamer".

Every later choice traces back to those. Warm, slightly brown blacks
instead of blue-grey ones are the room at night. One brass accent, like
lamp light on a fitting, marks what you can act on. A book serif for page
titles reads like the heading of an annotated game. When a choice could go
either way, `PRODUCT.md` breaks the tie.

## Colours as variables, in OKLCH

Every colour is still a variable in `:root` (lesson 28), and
`StylesheetTokensTest` still fails if a rule names one directly. The values
are now written in **OKLCH**:

```css
--accent: oklch(0.8 0.115 78);   /* lightness 0.8, chroma 0.115, hue 78 (amber) */
```

- **L** is lightness from 0 (black) to 1 (white), as the eye sees it.
  That makes contrast predictable: two colours with the same L look equally
  light, which isn't true of hex or `hsl()`.
- **C** is chroma, how colourful. The neutrals have a tiny chroma (0.003 to
  0.014) toward hue 60 to 80, so the greys lean warm, like wood, instead of
  being dead grey.
- **H** is hue, the angle round the colour wheel: about 30 is red, 78 is
  amber and 150 is green.

Dark mode redeclares the same names with its own values: not light
inverted, but a darker room with the same lamp. Each value's contrast with
the background is written beside it in the stylesheet: ink 14.6:1, muted
8.3:1, accent 10:1 in dark. Text needs 4.5:1.

## One header, one way between a player's pages

Every page now starts with the same fragment:

```html
<header th:replace="~{fragments/layout :: header(${player.username()}, 'results')}"></header>
```

`header(name, current)` draws the app's name and, when there's a player,
links to their seven pages. The current one is marked for both eyes and
ears:

```html
<a th:href="@{/players/{u}/results(u=${name})}"
   th:aria-current="${current == 'results'} ? 'page' : null">Results</a>
```

- **`aria-current="page"`** makes a screen reader say "Results, current
  page".
- **The CSS uses the same attribute:** `.player-nav a[aria-current="page"]`
  gets the accent's soft background. The accessible fact and the visual one
  can't disagree, because they're the same attribute.
- **`null` leaves the attribute out.** Thymeleaf writes nothing for a
  `null` value.

The old breadcrumb (`Chess Insights › Alice`) went from eleven templates,
replaced by this one fragment: DRY.

## One button, every state

A button is one class, `.button`, on a `<button>` or on a link that acts
like one (Replay a game, First, Next):

| State | How it shows |
|---|---|
| Normal | Brass background, dark text |
| Hover | A shade lighter (dark) or darker (light) |
| Pressed | `transform: scale(0.97)`, for 120 ms: it feels heard |
| Keyboard focus | A 2px brass outline, at once and never animated |
| Disabled | Half see-through, a "not allowed" pointer, no shrink |

`.button.secondary` is the quieter kind for actions beside the main one.
Only `transform` and colours are animated, because they're cheap for the
browser. Under `prefers-reduced-motion: reduce`, every transition is
switched off.

## Fields that match the theme

A native `<select>` draws its own arrow, which differs by browser and
ignores the theme. `appearance: none` removes it, and two CSS gradients
draw a new one:

```css
background-image:
  linear-gradient(45deg, transparent 50%, var(--muted) 50%),
  linear-gradient(135deg, var(--muted) 50%, transparent 50%);
```

Each gradient is a small square, half see-through and half `--muted`. Put
side by side, the two coloured halves meet in a "V". Because the arrow is
made of variables, it changes with dark mode. An SVG arrow image would
need a colour written into it.

The filter bar lays its fields out with one grid rule and no breakpoints:

```css
grid-template-columns: repeat(auto-fill, minmax(min(100%, 7.5rem), 1fr));
```

"As many columns as fit, each at least 7.5rem, sharing what's left." On a
laptop that's one row. On a 375 px phone it's two by two, where it used to
be one field per row. The first try used 9rem, and the phone check showed
it was still one per row.

## The dashboard: not four identical cards

The old dashboard was four cards of the same size, the look `PRODUCT.md`
asks to avoid. Now each part is shaped by its content:

- **Results** sits on the left, wider. Each colour shows its score large,
  a **won, drawn and lost bar**, and the same numbers in words.
- **Rating** is on the right: a sparkline per time control, stretched to the
  panel's width. `vector-effect: non-scaling-stroke` keeps the line 2px
  however far it's stretched.
- **Top leaks** run across the full width: numbered, the line in bold, the
  cost under it, "Replay a game" at the end of each row.
- **Explore** went: the header links to every page now.

The bar is three spans whose widths are the percentages:

```html
<div class="wdl" aria-hidden="true">
  <span class="won" th:style="|width: ${shares[0]}%|"></span>…
</div>
<p class="wdl-words">786 won, 45 drawn, 739 lost</p>
```

`aria-hidden="true"` hides the bar from screen readers, which get the
sentence instead. The colours never carry meaning on their own, the same
rule as "few games" in lesson 21. The test
`spellsOutWinsDrawsAndLossesBesideTheBar` checks both halves.

The grid is two columns of 7 and 5 parts above 56rem, one column below.
The leaks panel spans both columns with `grid-column: 1 / -1`, "from the
first line to the last".

## Checked, not assumed

| Check | Result |
|---|---|
| Lighthouse accessibility, 10 page types | 100 on every one |
| axe, 12 pages including 404s, light and dark | No violations |
| 375 px wide, 11 pages | No sideways scroll on any |
| Tests | 448, 0 failures |

Looking at the pages caught three things the tests didn't:

- a space before a comma ("3,133 games ,"), from a line break inside the
  template;
- the filter bar at one field per row on a phone;
- the leaks table wrapping "d6, 906 of 1,145" over two lines.

Each was fixed and checked again.

## How it was built

| Commit | Step |
|---|---|
| `test: expect one site header, navigation between a player's pages, and wins, draws and losses in words` | Red: 4 new test cases |
| `feat: one header on every page, with a player's pages to move between` | `fragments/layout.html` |
| `feat: one look for buttons, fields, the filter bar and tables, light and dark` | `app.css`, rewritten |
| `feat: a dashboard built around results, rating and leaks` | `player.html` |
| `feat: a home page that says what the app is for` | `home.html` |

## Your turn

Open the dashboard in dark mode and press Tab repeatedly. Can you always
see where you are? Then change `--accent` in the dark block to
`oklch(0.78 0.12 150)`, a green, and reload. One line changes every button,
the current tab and the rating lines. Put it back afterwards. Which feels
more like the study room?
