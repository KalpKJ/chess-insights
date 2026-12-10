# Product

## Register

product

## Users

Kalp, a club-level chess player, reviewing their own Chess.com games: after
a session, or when deciding what to practise. Unhurried, often in the
evening, on a laptop and sometimes a phone. Second audience: employers and
visitors arriving from Kalp's portfolio, who look for a few minutes and
judge the craft.

## Product Purpose

Chess Insights imports a player's Chess.com games and finds where they go
wrong: results by colour, time control and opening, rating over time, the
opening tree, and leaks (positions where the player scores below their
usual). Sprint 5 turns the leaks into drills, with Stockfish supplying the
better move. Success: the player knows what to practise next, and practises
it.

## Brand Personality

Calm study room. Focused, warm, unhurried: a wooden board under a lamp in a
quiet club room at night. Friendly rather than austere (closer to Chess.com's
approachability than to a bare tool), but never loud. The board is the
centrepiece; numbers are honest and readable.

## Anti-references

- A generic SaaS dashboard: rows of identical white cards, big hero numbers
  with tiny labels, gradient accents.
- Neon or "gamer" styling: glowing edges, heavy gradients, glassy panels.
- Chess.com's exact look: the green brand, its piece sets and its layout
  belong to Chess.com. Take its friendliness, not its identity.

## Design Principles

- **The board is the star.** Everything else frames positions and moves;
  chrome stays quiet around it.
- **Honest numbers.** Every score carries its sample size; few games are
  marked, never hidden. Readability beats decoration.
- **Works without JavaScript.** Every state has an address; pages are
  server-drawn HTML and SVG.
- **Calm, not empty.** Warmth comes from the wood, the type and a single
  accent, not from ornament.
- **One look, light and dark.** Dark is the favourite and gets the most
  care; light must stay just as usable.

## Accessibility & Inclusion

WCAG 2.2 AA. Lighthouse accessibility 100 on every page (Definition of
Done), no sideways scroll at 375 px, keyboard focus visible on every
control, nothing conveyed by colour alone (scores carry words and counts),
`prefers-reduced-motion` respected, the board described for screen readers.
